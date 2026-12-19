package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.app.integration.LineagePermissionAnalysis;
import io.ontoaxis.app.integration.WorkflowLineage;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 隔离库中的跨域依赖事实，测试不需要外部数据源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class LineageFixtures {

	private LineageFixtures() {
	}

	/**
	 * @param context 隔离数据库上下文
	 * @param actor 已授权管理员
	 */
	static void verify(AssertableApplicationContext context, AuthenticatedIdentity actor) {
		var db = context.getBean(DSLContext.class);
		UUID flow = UUID.randomUUID();
		UUID dataset = UUID.randomUUID();
		db.execute(
				"""
						insert into ont_data_source(id,issuer,subject,owner_name,name,catalog_name,purpose,enabled,created_at,updated_at,version)
						values('source1',?,?,'测试','交易库','sample_catalog','',true,now(),now(),1)
						""",
				actor.issuer(), actor.subject());
		db.execute(
				"""
						insert into ont_raw_table(id,source_id,schema_name,table_name,field_count,fields,fingerprint,synced_at,version)
						values('table1','source1','sales','orders',1,'[{}]',repeat('a',64),now(),1)
						""");
		db.execute("""
				insert into ont_pipeline_flow(id,issuer,subject,name,description,nodes,version,published_version)
				values(?,?,?,'交易汇总','','[]',4,2)
				""", flow, actor.issuer(), actor.subject());
		db.execute("""
				insert into ont_pipeline_release(flow_id,release_no,name,description,nodes,inputs,published_at)
				values(?,2,'交易汇总','','[{"tableId":"table1"}]','[]',now())
				""", flow);
		db.execute(
				"""
						with saved as (
						                insert into ont_dataset_manifest(id,issuer,subject,producer_id,output_id,owner_name,name,category,grain,
						                        description,current_version,latest_version)
						                values(?,?,?,?,'output','测试','订单汇总','','','',1,1) returning id
						            )
						            insert into ont_dataset_definition(manifest_id,revision,definition,published_at)
						            select id,1,jsonb_build_object('plan',jsonb_build_object('flowId',cast(? as text),'release',1,
						                'inputs','[{"tableId":"table1"}]'::jsonb,'sql','hidden_sql')),now() from saved
						            """,
				dataset, actor.issuer(), actor.subject(), flow, flow);
		var response = http(context, "/api/lineage/graph", null, 200);
		LineageViewFixtures.verify(context, actor);
		assertThat(response).contains("交易库", "sales.orders", "交易汇总", "订单汇总")
			.doesNotContain("hidden_sql", "sample_catalog");
		var nodes = new JsonMapper().readTree(response).at("/data/nodes");
		assertThat(nodes.size()).isEqualTo(4);
		for (var node : nodes) {
			var first = node.at("/inputs/0/id");
			switch (node.get("kind").asString()) {
				case "TABLE" -> assertThat(first.asString()).isEqualTo("source1");
				case "PIPELINE" -> assertThat(first.asString()).isEqualTo("table1");
				case "DATASET" -> {
					assertThat(first.asString()).isEqualTo(flow.toString());
					assertThat(node.at("/inputs/0/version").asLong()).isOne();
					assertThat(node.at("/inputs/1/id").asString()).isEqualTo("table1");
				}
				default -> assertThat(node.get("kind").asString()).isEqualTo("SOURCE");
			}
		}
		var graph = context.getBean(WorkflowLineage.class);
		var grant = new EffectiveAuthorizationDTO(actor, Set.of(),
				Set.of("lineage:graph:read", "dataset:definition:read"), Map.of(), Map.of());
		var limited = graph.graph(grant);
		assertThat(limited.nodes()).hasSize(1);
		assertThat(limited.nodes().getFirst().inputs()).isEmpty();
		permissions(context, grant);
	}

	/** 管理员只能分析自己看到的节点，普通用户不能通过指定目录账号探测授权。 */
	private static void permissions(AssertableApplicationContext context, EffectiveAuthorizationDTO limited) {
		var path = "/api/lineage/permissions";
		var json = new JsonMapper();
		var mine = json.readTree(http(context, path, null, 200)).at("/data");
		assertThat(mine.get("self").asBoolean()).isTrue();
		assertThat(mine.get("nodes").size()).isEqualTo(4);
		for (var node : mine.get("nodes"))
			assertThat(node.get("access").asString()).isEqualTo("VISIBLE");
		var other = json.readTree(http(context, path + "?subject=selected", null, 200)).at("/data");
		assertThat(other.get("self").asBoolean()).isFalse();
		assertThat(other.get("enabled").asBoolean()).isTrue();
		assertThat(other.get("nodes").size()).isEqualTo(4);
		for (var node : other.get("nodes"))
			assertThat(node.get("access").asString()).isEqualTo("BLOCKED");
		var disabled = json.readTree(http(context, path + "?subject=disabled", null, 200));
		assertThat(disabled.at("/data/enabled").asBoolean()).isFalse();
		http(context, path + "?actionId=" + UUID.randomUUID(), null, 404);
		var service = context.getBean(LineagePermissionAnalysis.class);
		assertThat(service.inspect(limited, "", "", "").nodes()).hasSize(1);
		assertThatThrownBy(() -> service.inspect(limited, "selected", "", "")).isInstanceOfSatisfying(
				BusinessException.class, ex -> assertThat(ex.code()).isEqualTo("LINEAGE_INSPECTION_DENIED"));
	}

}
