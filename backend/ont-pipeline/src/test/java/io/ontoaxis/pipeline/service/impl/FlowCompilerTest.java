package io.ontoaxis.pipeline.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.QueryResultDTO;
import io.ontoaxis.dataconnection.dto.RawInputDTO;
import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;
import io.ontoaxis.dataconnection.service.DataConnectionService;
import io.ontoaxis.pipeline.compiler.CompiledFlow;
import io.ontoaxis.pipeline.compiler.FlowCompiler;
import io.ontoaxis.pipeline.dto.FlowDetailDTO;
import io.ontoaxis.pipeline.dto.FlowInputDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.PublishedFlowDTO;
import io.ontoaxis.pipeline.repository.impl.JooqFlowRepository;
import io.ontoaxis.pipeline.vo.FlowPreviewVO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 验证规则图、列级约束、值绑定、质量门禁及同次查询对照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class FlowCompilerTest {

	private static final DataReadProperties READ_LIMITS = new DataReadProperties(125_000, 250, 200_000, 2_000_000, 80,
			90);

	private static final String SOURCE = """
			{"id":"s","kind":"SOURCE","sourceId":"erp","tableId":"orders","inputs":[]}
			""".strip();

	private static final String OUTPUT = """
			{"id":"out","kind":"OUTPUT","inputs":["n"]}
			""".strip();

	private static FlowNodeDTO node(String json) {
		return new JsonMapper().readValue(json.replace("{\"id\":", "{\"x\":0,\"y\":0,\"id\":"), FlowNodeDTO.class);
	}

	private static FlowCompiler compiler() {
		return compiler(null);
	}

	private static FlowCompiler compiler(TextModelGateway gateway) {
		return new FlowCompiler(n -> new RawInputDTO(n.sourceId(), n.tableId(), 0, "abc",
				"\"db\".\"public\".\"orders\"", List.of(new SourceMetadataDTO("id", "bigint"),
						new SourceMetadataDTO("status", "varchar"), new SourceMetadataDTO("value", "integer"))),
				gateway);
	}

	private static CompiledFlow compile(String rule) {
		return compiler().compile(List.of(node(SOURCE), node(rule), node(OUTPUT)), null, false);
	}

	@Test
	void sendsOnlySelectedFieldsAfterJoiningTwoSources() {
		var graph = List.of(node(SOURCE), node(SOURCE.replace("\"s\"", "\"s2\"").replace("orders", "customers")),
				node("""
						{"id":"j","kind":"JOIN","inputs":["s","s2"],"mapping":[{"from":"id","to":"id"}],"operator":"LEFT","target":"r_"}
						"""),
				node("""
						{"id":"n","kind":"USE_LLM","inputs":["j"],"fields":["r_status","value"],"target":"answer",
						"llm":{"providerId":"p","version":2,"model":"demo","prompt":"分类"}}
						"""));
		var requests = new ArrayList<Map<String, String>>();
		var flow = compiler((id, version, model, prompt) -> row -> {
			requests.add(row);
			return "ok";
		}).compile(graph, "n", false);
		assertThat(flow.readSql()).contains("\"r_status\" AS __oa_llm0", "\"value\" AS __oa_llm1")
			.doesNotContain("\"id\" AS __oa_llm", "\"r_id\" AS __oa_llm");
		var row = Arrays.asList("1", "paid", "42", "1", "active", "99", null, "active", "42");
		FlowRead.collect(flow, new QueryResultDTO(List.of(row), false), Instant.now());
		assertThat(requests).containsExactly(Map.of("r_status", "active", "value", "42"));
	}

	@Test
	void joinsWithoutPrefixWhenRightPrefixBlank() {
		var graph = List.of(node(SOURCE), node(SOURCE.replace("\"s\"", "\"s2\"").replace("orders", "customers")),
				node("""
						{"id":"j","kind":"JOIN","inputs":["s","s2"],"fields":["id"],"rightFields":["status"],
						"mapping":[{"from":"id","to":"id"}],"operator":"LEFT","target":""}
						"""), node("""
						{"id":"out","kind":"OUTPUT","inputs":["j"]}
						"""));
		var compiled = compiler().compileOutput(graph, "out");
		assertThat(compiled.fields()).extracting(f -> f.name()).containsExactly("id", "status");
		assertThat(compiled.readSql()).contains("AS \"status\"").doesNotContain("r_status");
		var legacy = List.of(node(SOURCE), node(SOURCE.replace("\"s\"", "\"s2\"").replace("orders", "customers")),
				node("""
						{"id":"j","kind":"JOIN","inputs":["s","s2"],"fields":["id"],"rightFields":["status"],
						"mapping":[{"from":"id","to":"id"}],"operator":"LEFT","target":""}
						"""), node("""
						{"id":"pick","kind":"SELECT","inputs":["j"],"fields":["id","r_status"]}
						"""), node("""
						{"id":"out","kind":"OUTPUT","inputs":["pick"]}
						"""));
		assertThat(compiler().compileOutput(legacy, "out").fields()).extracting(f -> f.name())
			.containsExactly("id", "status");
		var conflict = List
			.of(node(SOURCE), node(SOURCE.replace("\"s\"", "\"s2\"").replace("orders", "customers")), node("""
					{"id":"j","kind":"JOIN","inputs":["s","s2"],"mapping":[{"from":"id","to":"id"}],"operator":"LEFT"}
					"""), node("""
					{"id":"out","kind":"OUTPUT","inputs":["j"]}
					"""));
		assertThatThrownBy(() -> compiler().compileOutput(conflict, "out")).isInstanceOf(BusinessException.class)
			.hasMessageContaining("字段名重复");
	}

	@Test
	void projectsOutputForPreviewAndDeploymentWithoutDroppingQualityChecks() {
		var graph = List.of(node(SOURCE), node("""
				{"id":"n","kind":"QUALITY","inputs":["s"],"field":"status","operator":"REQUIRED","value":"WARN"}
				"""), node("""
				{"id":"out","kind":"OUTPUT","inputs":["n"],"mapping":[
				  {"from":"value","to":"金额"},{"from":"id","to":"id"},{"from":"value","to":"amount"}]}
				"""));
		var preview = compiler().compile(graph, "out", true);
		var deployed = compiler().compileOutput(graph, "out");
		assertThat(preview.fields()).isEqualTo(deployed.fields());
		assertThat(deployed.fields()).extracting(f -> f.name()).containsExactly("金额", "id", "amount");
		assertThat(deployed.fields().getFirst().type()).isEqualTo("integer");
		assertThat(deployed.fields().getFirst().origin()).isEqualTo("orders.value");
		assertThat(deployed.sql()).isEqualTo(preview.sql())
			.contains("SELECT \"value\" AS \"金额\", \"id\", \"value\" AS \"amount\", __oa_bad0 FROM");
		assertThat(preview.readSql()).contains("count_if(__oa_bad0) OVER ()");
	}

	@Test
	void rejectsInvalidOutputFieldsAndDefaultsToAllColumns() {
		for (String mapping : List.of("""
				{"from":"missing","to":"name"}
				""", """
				{"from":"id","to":"id"},{"from":"value","to":"ID"}
				""", """
				{"from":"id","to":"__oa_bad0"}
				""", """
				{"from":"id","to":"name; DROP"}
				""")) {
			var output = node("""
					{"id":"out","kind":"OUTPUT","inputs":["s"],"mapping":[%s]}
					""".formatted(mapping));
			assertThatThrownBy(() -> compiler().compileOutput(List.of(node(SOURCE), output), "out"))
				.isInstanceOf(BusinessException.class)
				.hasMessageContaining("节点 out");
		}
		var all = node("""
				{"id":"out","kind":"OUTPUT","inputs":["s"],"mapping":[]}
				""");
		assertThat(compiler().compileOutput(List.of(node(SOURCE), all), "out").fields()).extracting(f -> f.name())
			.containsExactly("id", "status", "value");
	}

	@Test
	void rejectsDeniedSourcesAndInvalidSelectionsBeforeOpeningModel() {
		var actor = new AuthenticatedIdentity("issuer", "user", "reader");
		var data = mock(DataConnectionService.class);
		var gateway = mock(TextModelGateway.class);
		var service = new DefaultPipelineService(data, mock(JooqFlowRepository.class), mock(FlowCatalogService.class),
				Optional.of(gateway), READ_LIMITS);
		var llm = """
				{"id":"n","kind":"USE_LLM","inputs":["s"],"fields":%s,"target":"answer",
				"llm":{"providerId":"p","version":2,"model":"demo","prompt":"分类"}}
				""";
		when(data.resolve(actor, "erp", "orders", true)).thenThrow(new BusinessException(403, "DENIED", "无数据访问权限"));
		var graph = List.of(node(SOURCE), node(llm.formatted("[\"status\"]")));
		assertThatThrownBy(() -> service.preview(actor, graph, "n", true)).hasMessage("无数据访问权限");
		for (var fields : List.of("[]", "[\"missing\"]", "[\"id\",\"id\"]")) {
			var invalid = List.of(node(SOURCE), node(llm.formatted(fields)));
			assertThatThrownBy(() -> compiler(gateway).compile(invalid, "n", false))
				.isInstanceOf(BusinessException.class)
				.hasMessageContaining("字段");
		}
		verifyNoInteractions(gateway);
	}

	@Test
	void limitsModelPreviewAndSkipsCallsForSchemaOrExcludedResult() {
		var actor = new AuthenticatedIdentity("issuer", "user", "reader");
		var data = mock(DataConnectionService.class);
		var input = compiler().compile(List.of(node(SOURCE)), "s", false).sources().getFirst();
		when(data.resolve(eq(actor), eq("erp"), eq("orders"), any(Boolean.class))).thenReturn(input);
		var requests = new ArrayList<Map<String, String>>();
		TextModelGateway gateway = (providerId, version, model, prompt) -> row -> {
			requests.add(row);
			return "ok";
		};
		var service = new DefaultPipelineService(data, mock(JooqFlowRepository.class), mock(FlowCatalogService.class),
				Optional.of(gateway), READ_LIMITS);
		var graph = List.of(node(SOURCE), node("""
				{"id":"n","kind":"USE_LLM","inputs":["s"],"fields":["status"],"target":"answer",
				"llm":{"providerId":"p","version":2,"model":"demo","prompt":"评价订单"}}
				"""), node("""
				{"id":"out","kind":"OUTPUT","inputs":["n"],"mapping":[{"from":"id","to":"id"}]}
				"""));
		assertThat(service.preview(actor, graph, "n", false).fields()).hasSize(4);
		assertThat(requests).isEmpty();
		when(data.query(eq(actor), any(), any(), any(), eq(3))).thenReturn(
				new QueryResultDTO(List.of(Arrays.asList("1", "paid", "42", null, "paid")), false),
				new QueryResultDTO(List.of(List.of("1", "paid")), false));
		assertThat(service.preview(actor, graph, "n", true).rows()).containsExactly(List.of("1", "paid", "42", "ok"));
		assertThat(service.preview(actor, graph, "out", true).rows()).containsExactly(List.of("1"));
		assertThat(requests).containsExactly(Map.of("status", "paid"));
	}

	@Test
	void invokesRegisteredModelOnlyOnSelectedRowsAndProjectsItsResult() {
		var calls = new ArrayList<Map<String, String>>();
		TextModelGateway gateway = (providerId, version, model, prompt) -> {
			assertThat(providerId).isEqualTo("p");
			assertThat(version).isEqualTo(2);
			assertThat(model).isEqualTo("demo");
			assertThat(prompt).isEqualTo("评价订单");
			return row -> {
				calls.add(row);
				return "已完成";
			};
		};
		var llm = node("""
				{"id":"n","kind":"USE_LLM","inputs":["s"],"fields":["status"],"target":"answer",
				"llm":{"providerId":"p","version":2,"model":"demo","prompt":"评价订单"}}
				""");
		var out = node(
				"""
						{"id":"out","kind":"OUTPUT","inputs":["n"],"mapping":[{"from":"answer","to":"result"},{"from":"id","to":"id"}]}
						""");
		var graph = List.of(node(SOURCE), llm, out);
		var compiled = compiler(gateway).compileOutput(graph, "out");
		assertThat(compiled.readSql()).contains("\"status\" AS __oa_llm0").doesNotContain("评价订单", "demo");
		assertThat(compiled.fields()).extracting(f -> f.name()).containsExactly("result", "id");
		assertThatThrownBy(() -> compiled.filtered("result", "x")).isInstanceOf(BusinessException.class);
		assertThat(calls).isEmpty();
		var result = FlowRead.collect(compiled, new QueryResultDTO(List.of(Arrays.asList(null, "7", "paid")), false),
				Instant.now());
		assertThat(result.preview().rows()).containsExactly(List.of("已完成", "7"));
		assertThat(calls).containsExactly(Map.of("status", "paid"));
		var received = new ArrayList<List<String>>();
		var batches = new FlowBatchReceiver(compiled, Instant.now(), received::addAll);
		batches.accept(List.of(Arrays.asList(null, "8", null)));
		assertThat(received).containsExactly(List.of("已完成", "8"));
		assertThat(calls.getLast()).containsEntry("status", null);
		assertThatThrownBy(() -> compiler().compile(graph, "n", true)).isInstanceOf(BusinessException.class);
		var invalid = node("""
				{"id":"f","kind":"FILTER","inputs":["n"],"field":"answer","operator":"EQ","value":"1"}
				""");
		assertThatThrownBy(() -> compiler(gateway).compile(List.of(node(SOURCE), llm, invalid), "f", false))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("Use LLM");
	}

	@Test
	void usesOnlyBoundConstants() {
		var result = compile("""
				{"id":"n","kind":"FILTER","inputs":["s"],"field":"status","operator":"EQ","value":"X' OR 1=1 --"}
				""");
		assertThat(result.sql()).contains("WHERE \"status\" = ?").doesNotContain("1=1", "SELECT *");
		assertThat(result.parameters()).containsExactly("X' OR 1=1 --");
		assertThat(result.plan("flow", 1, "test", "out").inputs()).isEqualTo(result.dependencies());
	}

	@Test
	void rejectsCyclesDisconnectedNodesAndStaleFields() {
		assertThatThrownBy(() -> compile("""
				{"id":"n","kind":"SELECT","inputs":["out"],"fields":["id"]}
				""")).isInstanceOf(BusinessException.class).hasMessageContaining("循环");
		assertThatThrownBy(() -> compile("""
				{"id":"n","kind":"SOURCE","inputs":[],"sourceId":"erp","tableId":"orders"}
				""")).hasMessageContaining("未连接");
		assertThatThrownBy(() -> compile("""
				{"id":"n","kind":"SELECT","inputs":["s"],"fields":["missing"]}
				""")).hasMessageContaining("节点 n").hasMessageContaining("字段不存在");
	}

	@Test
	void refusesUncheckedExpressionsAndBadTypes() {
		assertThatThrownBy(() -> compile("""
				{"id":"n","kind":"CAST","inputs":["s"],"field":"status","operator":"varchar);drop table orders"}
				""")).hasMessageContaining("类型");
		assertThatThrownBy(() -> compile("""
				{"id":"n","kind":"RENAME","inputs":["s"],"field":"status","target":"id"}
				""")).hasMessageContaining("重复");
		assertThatThrownBy(() -> compile("""
				{"id":"n","kind":"FILTER","inputs":["s"],"field":"id","operator":"EQ","value":"4.5"}
				""")).hasMessageContaining("类型");
		assertThatThrownBy(() -> compile(
				"""
						{"id":"n","kind":"CALCULATE","inputs":["s"],"field":"id","operator":"DIVIDE","value":"0","target":"ratio"}
						"""))
			.hasMessageContaining("除数");
	}

	@Test
	void joinsMapsAndAggregatesValidatedFields() {
		var graph = List.of(node(SOURCE), node(SOURCE.replace("\"s\"", "\"s2\"")),
				node("""
						{"id":"j","kind":"JOIN","inputs":["s","s2"],"mapping":[{"from":"id","to":"id"}],"operator":"LEFT","target":"r_"}
						"""),
				node("""
						{"id":"m","kind":"MAP","inputs":["j"],"field":"status","mapping":[{"from":"paid","to":"已付款"}]}
						"""),
				node("""
						{"id":"n","kind":"AGGREGATE","inputs":["m"],"keys":["status"],"field":"r_value","target":"total","operator":"SUM"}
						"""),
				node(OUTPUT));
		var result = compiler().compile(graph, null, false).filtered("total", "42");
		assertThat(result.readSql()).contains("LEFT JOIN", "CASE \"status\" WHEN ? THEN ?", "GROUP BY \"status\"",
				"WHERE \"total\" = CAST(? AS BIGINT)");
		assertThat(result.parameters()).containsExactly("paid", "已付款", "42");
		assertThat(result.fields().getLast().type()).isEqualTo("bigint");
	}

	@Test
	void deduplicatesByPriorityAndConvertsUnits() {
		var order = compile("""
				{"id":"n","kind":"DEDUP","inputs":["s"],"keys":["id"],"field":"value","operator":"DESC"}
				""");
		assertThat(order.sql()).contains("PARTITION BY \"id\" ORDER BY \"value\" DESC NULLS LAST");
		var convert = compile("""
				{"id":"n","kind":"UNIT","inputs":["s"],"field":"value","target":"yuan","value":"0.01"}
				""");
		assertThat(convert.parameters()).containsExactly("0.01");
		assertThat(convert.fields().getLast().name()).isEqualTo("yuan");
		assertThat(convert.fields().getLast().type()).isEqualTo("decimal(38,2)");
		assertThat(convert.sql()).contains("decimal(30,2)").doesNotContain("0.01");
		assertThat(convert.filtered("yuan", "123.10").parameters()).containsExactly("0.01", "123.10");
		assertThatThrownBy(() -> convert.filtered("yuan", "123.101")).hasMessageContaining("精度");
	}

	@Test
	void rendersExplicitTextWidthAndSafeDivision() {
		var fill = compile("""
				{"id":"n","kind":"FILL","inputs":["s"],"field":"status","value":"待确认"}
				""");
		assertThat(fill.sql()).contains("CAST(coalesce(\"status\", ?) AS VARCHAR)");
		assertThat(fill.fields().get(1).type()).isEqualTo("varchar");
		var quotient = compile(
				"""
						{"id":"n","kind":"CALCULATE","inputs":["s"],"field":"id","operator":"DIVIDE","other":"value","target":"ratio"}
						""");
		assertThat(quotient.sql()).contains("NULLIF(CAST(\"value\" AS DOUBLE), 0)");
	}

	@Test
	void comparesTheSameRowsIncludingRealNulls() {
		var graph = List.of(node(SOURCE), node("""
				{"id":"n","kind":"FILL","inputs":["s"],"field":"status","value":"未知"}
				"""));
		var result = compiler().compile(graph, "n", true);
		assertThat(result.readSql()).contains("coalesce", "__oa_before");
		var read = FlowRead.collect(result,
				new QueryResultDTO(List.of(Arrays.asList("1", "未知", "2", "1", null, "2")), false), Instant.now());
		assertThat(read.preview().beforeRows().getFirst()).containsExactly("1", null, "2");
		assertThat(FlowPreviewVO.fromDTO(read.preview()).beforeRows().getFirst()).containsExactly("1", null, "2");
		assertThat(read.preview().rows().getFirst()).containsExactly("1", "未知", "2");
		assertThat(read.preview().hits()).isEqualTo(1);
	}

	@Test
	void bindsTheHistoricalGraphAndRejectsChangedDependencies() {
		var actor = new AuthenticatedIdentity("issuer", "user", "reader");
		var repository = mock(JooqFlowRepository.class);
		var sources = mock(DataConnectionService.class);
		var catalog = mock(FlowCatalogService.class);
		var service = new DefaultPipelineService(sources, repository, catalog, Optional.empty(), READ_LIMITS);
		var graph = List.of(node(SOURCE), node("""
				{"id":"n","kind":"SELECT","inputs":["s"],"fields":["status","id"]}
				"""), node(OUTPUT));
		var original = compiler().compile(graph, null, false);
		var input = original.sources().getFirst();
		var detail = new FlowDetailDTO("f", "历史", "", 8L, 1L, graph, null);
		when(repository.published(actor, "f", 1L)).thenReturn(new PublishedFlowDTO(detail, original.dependencies()));
		when(sources.resolve(actor, "erp", "orders", true)).thenReturn(input,
				new RawInputDTO("erp", "orders", 0, "changed", input.relation(), input.fields()),
				new RawInputDTO("erp", "orders", 1, "abc", input.relation(), input.fields()));
		var plan = original.plan("f", 1, "历史", "out");
		when(sources.query(eq(actor), any(), any(), any(), eq(2))).thenReturn(new QueryResultDTO(List.of(), false));
		assertThat(service.execute(actor, plan, "", "", 2).rows()).isEmpty();
		assertThatThrownBy(() -> service.execute(actor, plan, "", "", 2)).hasMessageContaining("表结构已变更");
		assertThatThrownBy(() -> service.execute(actor, plan, "", "", 2)).hasMessageContaining("来源");
	}

	@Test
	void registersEachRawTableOnlyOnceInStableOrder() {
		var actor = new AuthenticatedIdentity("issuer", "user", "reader");
		var repository = mock(JooqFlowRepository.class);
		var sources = mock(DataConnectionService.class);
		var catalog = new FlowCatalogService(repository, sources);
		var a = new FlowInputDTO("erp", "a", 3, "abc");
		var b = new FlowInputDTO("db", "b", 2, "xyz");
		var dependencies = List.of(b, a, b);
		var current = new FlowDetailDTO("flow", "订单", "", 6L, 3L, List.of(), null);
		when(repository.draft(actor, "flow")).thenReturn(current);
		assertThat(catalog.publish(actor, "flow", 5, dependencies)).isEqualTo(current);
		var order = inOrder(repository, sources);
		order.verify(repository).publish(actor, "flow", 5, dependencies);
		order.verify(repository).draft(actor, "flow");
		order.verify(sources).retain(actor, "erp", "a", 3, "abc", "flow", 3);
		order.verify(sources).retain(actor, "db", "b", 2, "xyz", "flow", 3);
		order.verifyNoMoreInteractions();
	}

	@Test
	void filtersWithinOneSampleEvenWhenTheColumnContainsNulls() {
		var graph = List.of(node(SOURCE), node("""
				{"id":"n","kind":"FILTER","inputs":["s"],"field":"status","operator":"EQ","value":"ok"}
				"""));
		var plan = compiler().compile(graph, "n", true);
		assertThat(plan.sql()).contains("WHERE __oa_keep");
		assertThat(plan.readSql()).doesNotContain("WHERE __oa_keep");
		var result = new QueryResultDTO(List.of(Arrays.asList("1", null, "2", "1", null, "2", null),
				List.of("2", "ok", "3", "2", "ok", "3", "true")), false);
		var preview = FlowRead.collect(plan, result, Instant.now()).preview();
		assertThat(preview.beforeRows()).hasSize(2);
		assertThat(preview.rows()).containsExactly(List.of("2", "ok", "3"));
		assertThat(preview.hits()).isOne();
	}

	@Test
	void streamsOneValidatedReadWithoutRetainingRowsOrDuplicatingWindowFaults() {
		var actor = new AuthenticatedIdentity("issuer", "user", "reader");
		var repository = mock(JooqFlowRepository.class);
		var sources = mock(DataConnectionService.class);
		var catalog = mock(FlowCatalogService.class);
		var service = new DefaultPipelineService(sources, repository, catalog, Optional.empty(), READ_LIMITS);
		var graph = List.of(node(SOURCE), node("""
				{"id":"n","kind":"QUALITY","inputs":["s"],"field":"status","operator":"REQUIRED","value":"ISOLATE"}
				"""), node(OUTPUT));
		var flow = compiler().compile(graph, null, false);
		var detail = new FlowDetailDTO("f", "历史", "", 8L, 1L, graph, null);
		var plan = flow.plan("f", 1L, "历史", "out");
		when(repository.published(actor, "f", 1L)).thenReturn(new PublishedFlowDTO(detail, flow.dependencies()));
		when(sources.resolve(actor, "erp", "orders", true)).thenReturn(flow.sources().getFirst());
		when(sources.queryBatches(eq(actor), eq(flow.sources()), eq(flow.readSql()), eq(flow.parameters()), eq(2),
				eq(3), any()))
			.thenAnswer(call -> {
				Consumer<List<List<String>>> sink = call.getArgument(6);
				sink.accept(List.of(List.of("1", "ok", "2", "false", "1"), Arrays.asList("2", null, "4", "true", "1")));
				sink.accept(List.of(List.of("3", "yes", "6", "false", "1")));
				return true;
			});
		var received = new ArrayList<List<List<String>>>();
		var result = service.executeBatches(actor, plan, null, null, 2, 3, received::add);
		assertThat(received).containsExactly(List.of(List.of("1", "ok", "2")), List.of(List.of("3", "yes", "6")));
		assertThat(result.rows()).isEmpty();
		assertThat(result.issues()).hasSize(1);
		assertThat(result.truncated()).isTrue();
		verify(sources).queryBatches(eq(actor), eq(flow.sources()), eq(flow.readSql()), eq(flow.parameters()), eq(2),
				eq(3), any());
		verify(catalog).recordRun(any(), any(), eq("f"), eq(1L), any(), eq(2), eq("TRUNCATED"), any());
		assertThatThrownBy(() -> service.executeBatches(actor, plan, null, null, 501, 1000, received::add))
			.hasMessageContaining("分批");
	}

	@Test
	void rejectsBeforeDeliveryAndDoesNotReplayConsumerFailures() {
		var reject = compile("""
				{"id":"n","kind":"QUALITY","inputs":["s"],"field":"status","operator":"UNIQUE","value":"REJECT"}
				""");
		var delivery = new ArrayList<List<List<String>>>();
		var batch = new FlowBatchReceiver(reject, Instant.now(), delivery::add);
		batch.accept(List.of(List.of("1", "ok", "4", "false", "2")));
		batch.accept(List.of(List.of("2", "repeat", "4", "true", "2"), List.of("3", "repeat", "4", "true", "2")));
		assertThat(delivery).isEmpty();
		assertThat(batch.finish(false).rejected()).isTrue();
		var plain = compile("""
				{"id":"n","kind":"SELECT","inputs":["s"],"fields":["id"]}
				""");
		var failed = new FlowBatchReceiver(plain, Instant.now(), rows -> {
			delivery.add(rows);
			throw new IllegalStateException("cancelled");
		});
		assertThatThrownBy(() -> failed.accept(List.of(List.of("1")))).hasMessage("cancelled");
		assertThat(delivery).hasSize(1);
	}

	@Test
	void enforcesQualityBeforeReturningRows() {
		for (String action : List.of("WARN", "REJECT", "ISOLATE")) {
			var compiled = compile("""
					{"id":"n","kind":"QUALITY","inputs":["s"],"field":"status","operator":"REQUIRED","value":"%s"}
					""".formatted(action));
			assertThat(compiled.readSql()).contains("count_if(__oa_bad0) OVER ()");
			var sample = new QueryResultDTO(
					List.of(Arrays.asList("1", null, "4", "true", "1"), List.of("2", "ok", "8", "false", "1")), true);
			var result = FlowRead.collect(compiled, sample, Instant.now());
			assertThat(result.rejected()).isEqualTo(action.equals("REJECT"));
			assertThat(result.preview().rows()).hasSize(action.equals("WARN") ? 2 : action.equals("ISOLATE") ? 1 : 0);
			assertThat(result.preview().truncated()).isTrue();
			assertThat(result.faults()).hasSize(1);
			assertThat(result.faults().getFirst().nodeId()).isEqualTo("n");
		}
	}

}
