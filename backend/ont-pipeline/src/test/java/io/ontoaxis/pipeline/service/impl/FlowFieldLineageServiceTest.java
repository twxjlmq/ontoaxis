package io.ontoaxis.pipeline.service.impl;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.RawInputDTO;
import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;
import io.ontoaxis.dataconnection.service.DataConnectionService;
import io.ontoaxis.pipeline.compiler.FlowCompiler;
import io.ontoaxis.pipeline.dto.FlowDetailDTO;
import io.ontoaxis.pipeline.dto.FlowFieldLineageDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.PipelinePlanDTO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 使用真实编译器生成计划，只从指定版本的规则和已登记列结构推导血缘。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class FlowFieldLineageServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "owner");

	private final FlowCatalogService catalog = mock(FlowCatalogService.class);

	private final DataConnectionService data = mock(DataConnectionService.class);

	private final FlowFieldLineageService service = new FlowFieldLineageService(catalog, data);

	/**
	 * 构造部署时登记的原始表结构。
	 * @param table 原始表标识
	 * @return 数据源版本为一的测试输入
	 */
	private RawInputDTO raw(String table) {
		return new RawInputDTO("db", table, 1, "hash", "secret_relation",
				List.of(new SourceMetadataDTO("id", "bigint"), new SourceMetadataDTO("price", "bigint"),
						new SourceMetadataDTO("qty", "bigint"), new SourceMetadataDTO("status", "varchar")));
	}

	/**
	 * 固定发布版本并使用生产编译器生成部署计划。
	 * @param json 含有 out 输出节点的规则图
	 * @return 第七次发布时的输出计划
	 */
	private PipelinePlanDTO plan(String json) {
		var graph = List
			.of(new JsonMapper().readValue(json.replace("{\"id\":", "{\"x\":0,\"y\":0,\"id\":"), FlowNodeDTO[].class));
		when(catalog.detail(actor, "flow", 7L)).thenReturn(new FlowDetailDTO("flow", "test", "", 20, 7, graph, null));
		return new FlowCompiler(node -> raw(node.tableId())).compileOutput(FlowBindings.resolve(graph), "out")
			.plan("flow", 7, "test", "out");
	}

	/**
	 * 新列依赖两个操作数，连续的聚合指标各自只读取分组前列，输出允许另外改名。
	 */
	@Test
	void projectsDerivationsAndGroupedMetricsWithoutLeakingValues() {
		var plan = plan("""
				[{"id":"s","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"orders"},
				 {"id":"t","kind":"TRANSFORM","inputs":["s"],"steps":[
				   {"kind":"RENAME","field":"price","target":"amount"},
				   {"kind":"DERIVE","target":"line","expression":{"op":"MULTIPLY","args":[
				     {"op":"COLUMN","value":"amount"},{"op":"COLUMN","value":"qty"}]}},
				   {"kind":"SELECT","fields":["line","status","id"]},
				   {"kind":"AGGREGATE","field":"line","operator":"SUM","target":"total","fields":["status"]},
				   {"kind":"AGGREGATE","field":"id","operator":"COUNT","target":"count","fields":["status"]},
				   {"kind":"DERIVE","target":"fixed","expression":{"op":"STRING","value":"secret_literal"}}]},
				 {"id":"out","kind":"OUTPUT","inputs":["t"],"mapping":[{"from":"total","to":"paid"},
				  {"from":"count","to":"count"},{"from":"status","to":"status"},{"from":"fixed","to":"fixed"}]}]
				""");
		when(data.resolve(actor, "db", "orders", false)).thenReturn(raw("orders"));
		var fields = service.trace(actor, plan);
		assertThat(fields).containsExactly(
				new FlowFieldLineageDTO("paid", List.of("orders.price", "orders.qty"), List.of("s", "t", "out"), true),
				new FlowFieldLineageDTO("count", List.of("orders.id"), List.of("s", "t", "out"), true),
				new FlowFieldLineageDTO("status", List.of("orders.status"), List.of("s", "t", "out"), true),
				new FlowFieldLineageDTO("fixed", List.of(), List.of("t", "out"), true));
		assertThat(fields.toString()).doesNotContain("secret_", "SELECT");
		verify(data).resolve(actor, "db", "orders", false);
	}

	/**
	 * 只遍历部署计划指定的输出，右列前缀与关联键不改变值来源。
	 */
	@Test
	void tracesOnlySelectedJoinSideAndBothUnionBranches() {
		var plan = plan("""
				[{"id":"a","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"orders"},
				 {"id":"b","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"archive"},
				 {"id":"c","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"clients"},
				 {"id":"d","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"other"},
				 {"id":"u","kind":"UNION","inputs":["a","b"]},
				 {"id":"j","kind":"JOIN","inputs":["u","c"],"fields":["price"],"rightFields":["status"],
				   "mapping":[{"from":"id","to":"id"}],"operator":"LEFT","target":"client_"},
				 {"id":"alt","kind":"OUTPUT","inputs":["d"]},
				 {"id":"out","kind":"OUTPUT","inputs":["j"]}]
				""");
		for (String table : List.of("orders", "archive", "clients"))
			when(data.resolve(actor, "db", table, false)).thenReturn(raw(table));
		var client = new FlowFieldLineageDTO("client_status", List.of("clients.status"), List.of("c", "j", "out"),
				true);
		assertThat(service.trace(actor, plan)).containsExactly(new FlowFieldLineageDTO("price",
				List.of("orders.price", "archive.price"), List.of("a", "b", "u", "j", "out"), true), client);
		verify(data, never()).resolve(actor, "db", "other", false);
		when(data.resolve(actor, "db", "archive", false)).thenThrow(new BusinessException(404, "MISSING", "表已移除"));
		assertThat(service.trace(actor, plan)).containsExactly(
				new FlowFieldLineageDTO("price", List.of("orders.price"), List.of("a", "u", "j", "out"), false),
				client);
	}

	/**
	 * 右表前缀留空时按原名追踪输出字段。
	 */
	@Test
	void tracesUnprefixedJoinFieldsWhenPrefixBlank() {
		var plan = plan("""
				[{"id":"a","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"orders"},
				 {"id":"b","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"clients"},
				 {"id":"j","kind":"JOIN","inputs":["a","b"],"fields":["price"],"rightFields":["status"],
				  "mapping":[{"from":"id","to":"id"}],"operator":"LEFT","target":""},
				 {"id":"pick","kind":"SELECT","inputs":["j"],"fields":["r_status"]},
				 {"id":"out","kind":"OUTPUT","inputs":["pick"]}]
				""");
		when(data.resolve(actor, "db", "orders", false)).thenReturn(raw("orders"));
		when(data.resolve(actor, "db", "clients", false)).thenReturn(raw("clients"));
		assertThat(service.trace(actor, plan)).containsExactly(
				new FlowFieldLineageDTO("status", List.of("clients.status"), List.of("b", "j", "pick", "out"), true));
	}

	/**
	 * 真、假两个端口在值依赖中共享相同的源列，结构指纹变化后不沿用旧结果。
	 */
	@Test
	void memoizesSharedInputsAndRejectsDrift() {
		var plan = plan("""
				[{"id":"s","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"orders","fields":["id"]},
				 {"id":"split","kind":"SPLIT","inputs":["s"],"steps":[{"kind":"FILTER",
				  "expression":{"op":"NOT_NULL","args":[{"op":"COLUMN","value":"id"}]}}]},
				 {"id":"all","kind":"UNION","inputs":["split:true","split:false"]},
				 {"id":"out","kind":"OUTPUT","inputs":["all"]}]
				""");
		var raw = raw("orders");
		when(data.resolve(actor, "db", "orders", false)).thenReturn(raw,
				new RawInputDTO("db", "orders", 1, "drift", raw.relation(), raw.fields()));
		assertThat(service.trace(actor, plan)).containsExactly(
				new FlowFieldLineageDTO("id", List.of("orders.id"), List.of("s", "split", "all", "out"), true));
		verify(data).resolve(actor, "db", "orders", false);
		var drift = service.trace(actor, plan).getFirst();
		assertThat(drift.complete()).isFalse();
		assertThat(drift.sources()).isEmpty();
	}

	/**
	 * 即使登记列和结构指纹都未改变，数据源版本变化也会使该输入分支失效。
	 */
	@Test
	void excludesChangedSourceVersionWithSameFingerprint() {
		var plan = plan("""
				[{"id":"s","kind":"SOURCE","inputs":[],"sourceId":"db","tableId":"orders","fields":["id"]},
				 {"id":"out","kind":"OUTPUT","inputs":["s"]}]
				""");
		var original = raw("orders");
		var changed = new RawInputDTO(original.sourceId(), original.tableId(), original.sourceVersion() + 1,
				original.fingerprint(), original.relation(), original.fields());
		when(data.resolve(actor, "db", "orders", false)).thenReturn(changed);
		assertThat(service.trace(actor, plan))
			.containsExactly(new FlowFieldLineageDTO("id", List.of(), List.of("s", "out"), false));
	}

	/**
	 * 不使用工作稿或计划中的 SQL 替代不可访问的发布版本。
	 */
	@Test
	void checksPublishedVersionBeforeAnyInput() {
		var plan = new PipelinePlanDTO("flow", 7, "test", List.of(), "secret", List.of(), List.of(), "out");
		var missing = new BusinessException(404, "FLOW_MISSING", "管道或版本不存在");
		when(catalog.detail(actor, "flow", 7L)).thenThrow(missing);
		assertThatThrownBy(() -> service.trace(actor, plan)).isSameAs(missing);
		verifyNoInteractions(data);
	}

}
