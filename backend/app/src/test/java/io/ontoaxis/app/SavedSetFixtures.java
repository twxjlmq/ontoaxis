package io.ontoaxis.app;

import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 通过真实的对象浏览器查询验证动态条件、固定成员和历史版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class SavedSetFixtures {

	private static final String ROOT = "/api/object/set";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	/**
	 * @param context 已绑定测试用户的 MVC 上下文
	 */
	SavedSetFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/** 新增对象立即进入动态范围，固定清单和旧版条件保持不变。 */
	void verify() {
		var db = context.getBean(DSLContext.class);
		String type = ObjectLinkFixtures.type(context, "SavedOrder");
		String first = ObjectLinkFixtures.instance(db, type, "ORDER-1", "alice");
		String dynamic = definition(type, "动态订单", "DYNAMIC", "ORDER", "[]", 0);
		String fixed = definition(type, "固定订单", "STATIC", "", "[\"" + first + "\"]", 0);
		var created = call(ROOT + "/create", dynamic);
		String path = ROOT + "/" + created.at("/summary/id").asString();
		String pinned = ROOT + "/" + call(ROOT + "/create", fixed).at("/summary/id").asString();
		assertThat(count(type, created)).isOne();
		assertThat(http(context, "/api/lineage/graph", null, 200)).contains("动态订单", "固定订单", type);
		ObjectLinkFixtures.instance(db, type, "ORDER-2", "bob");
		assertThat(count(type, call(path + "/detail", null))).isEqualTo(2);
		assertThat(count(type, call(pinned + "/detail", null))).isOne();
		var changed = definition(type, "动态订单", "DYNAMIC", "ORDER-2", "[]", 1);
		assertThat(count(type, call(path + "/update", changed))).isOne();
		http(context, path + "/update", changed, 409);
		assertThat(count(type, call(path + "/detail?version=1", null))).isEqualTo(2);
		assertThat(call(path + "/history", null).get("total").asInt()).isEqualTo(2);
		assertThat(call(ROOT + "/list?typeId=" + type, null).get("total").asInt()).isEqualTo(2);
		http(context, path + "/delete", "{\"version\":1}", 409);
		http(context, path + "/delete", "{\"version\":2}", 200);
		http(context, path + "/detail", null, 404);
		http(context, path + "/detail?version=1", null, 404);
		http(context, path + "/history", null, 404);
		db.execute("update ont_object_instance set deleted_at=now() where id=?", java.util.UUID.fromString(first));
		var empty = call(pinned + "/detail", null);
		assertThat(empty.at("/query/expression/0/ids").isArray()).isTrue();
		assertThat(empty.at("/query/expression/0/ids").size()).isZero();
		assertThat(count(type, empty)).isZero();
		assertThat(call(ROOT + "/list?typeId=" + type, null).get("total").asInt()).isOne();
	}

	/**
	 * @param type 对象类型
	 * @param set 已加载的固定版本
	 * @return 完整查询范围的对象总数
	 */
	private int count(String type, JsonNode set) {
		return call("/api/object/instance/" + type + "/query", set.get("query").toString()).get("total").asInt();
	}

	/** 以浏览器实际分页结构构造保存命令。 */
	private String definition(String type, String title, String kind, String term, String ids, int version) {
		return """
				{"typeId":"%s","name":"%s","description":"","kind":"%s","version":%d,"query":{
				"search":"%s","filters":[],"sort":"","descending":false,"page":1,"pageSize":20},"ids":%s}
				""".formatted(type, title, kind, version, term, ids);
	}

	/** 读取成功响应。 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

}
