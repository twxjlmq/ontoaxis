package io.ontoaxis.app;

import java.util.UUID;

import io.ontoaxis.object.dto.GraphQueryDTO;
import org.jooq.DSLContext;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 在当前起点保存查询，不保留路径或业务属性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class GraphViewFixtures {

	private GraphViewFixtures() {
	}

	/** 使用真实对象和图查询端点验证保存、同名保护、重开和删除。 */
	static void verify(AssertableApplicationContext context, GraphQueryDTO query) {
		var json = new JsonMapper();
		String base = "/api/object/graph/views";
		String list = base + "?startId=" + query.startId();
		String definition = """
				{"name":"订单追溯","query":%s,"table":false}
				""".formatted(json.writeValueAsString(query));
		var saved = json.readTree(http(context, base + "/create", definition, 200)).get("data");
		String id = saved.path("id").asString();
		assertThat(id).isNotBlank();
		http(context, base + "/create", definition, 409);
		var row = json.readTree(http(context, list, null, 200)).at("/data/0");
		assertThat(row.path("id").asString()).isEqualTo(id);
		assertThat(row.path("query").path("startId").asString()).isEqualTo(query.startId());
		assertThat(row.has("paths")).isFalse();
		assertThat(json.readTree(http(context, "/api/object/graph/paths", row.path("query").toString(), 200))
			.at("/data/total")
			.asInt()).isPositive();
		var db = context.getBean(DSLContext.class);
		var link = UUID.fromString(query.linkTypeIds().getFirst());
		db.execute("update ont_link_type set deleted_at=now() where id=?", link);
		try {
			var stale = json.readTree(http(context, list, null, 200)).at("/data/0");
			assertThat(stale.path("id").asString()).isEqualTo(id);
			assertThat(stale.path("name").asString()).isEqualTo("订单追溯");
			assertThat(stale.path("query").isNull()).isTrue();
			assertThat(stale.toString()).doesNotContain(link.toString(), query.startId());
			http(context, base + "/" + id + "/delete", "{}", 200);
		}
		finally {
			db.execute("update ont_link_type set deleted_at=null where id=?", link);
		}
		var replacement = json.readTree(http(context, base + "/create", definition, 200)).at("/data/id").asString();
		assertThat(replacement).isNotBlank().isNotEqualTo(id);
		http(context, base + "/" + replacement + "/delete", "{}", 200);
		assertThat(json.readTree(http(context, list, null, 200)).path("data").isEmpty()).isTrue();
	}

}
