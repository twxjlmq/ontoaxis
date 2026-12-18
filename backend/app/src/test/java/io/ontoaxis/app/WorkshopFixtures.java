package io.ontoaxis.app;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 使用真实对象、动作和 Logic 发布版本验证 Workshop 的写入、运行、权限和审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class WorkshopFixtures {

	private static final String ROOT = "/api/workshop/app";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	private final Consumer<String> login;

	private final DSLContext db;

	/** 在同一隔离库切换真实 MVC 会话。 */
	WorkshopFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
		this.db = context.getBean(DSLContext.class);
	}

	/** 覆盖从选择对象到发布、权限重查和回退的完整路径。 */
	void verify(AuthenticatedIdentity owner) {
		var actions = new ActionFixtures(context, login);
		String type = ObjectLinkFixtures.type(context, "WorkshopOrder");
		String create = actions.define("WorkshopCreate", "CREATE", type, "", "", "");
		String edit = actions.define("WorkshopEdit", "EDIT", type, "", "", "");
		String object = call(create + "/execute", actions.request("", 0, Map.of("number", "original")))
			.at("/result/objectId")
			.asString();
		call(create + "/execute", actions.request("", 0, Map.of("number", "second")));
		verifySets(type);
		verifyAnalysis(type, object);
		String function = call("/api/logic/function/create", """
				{"version":0,"definition":{"code":"WorkshopTitle","name":"标题","description":"",
				"inputs":[{"name":"key","type":"STRING","description":""}],
				"blocks":[{"name":"upper","operator":"UPPER","arguments":[{"kind":"REF","value":"key"}]}],
				"outputType":"STRING","tests":[]}}
				""").at("/summary/id").asString();
		call("/api/logic/function/" + function + "/publish", version(1));
		String body = """
				{"name":"订单工作台","description":"查询与处理",
				"variables":[{"id":"orders","name":"订单","kind":"OBJECT_SET","typeId":"%s","value":""}],
				"pages":[{"id":"page","name":"首页","sections":[{"id":"area","name":"待办","columns":2,"widgets":[
				{"id":"table","name":"订单","kind":"TABLE","source":"orders","fields":["number"],"text":"",
				 "refId":"","version":0,"bindings":{}},
				{"id":"title","name":"标题","kind":"FUNCTION","source":"orders","fields":[],"text":"",
				 "refId":"%s","version":1,"bindings":{"key":"$field.number"}},
				{"id":"change","name":"修改","kind":"ACTION","source":"orders","fields":[],"text":"",
				 "refId":"%s","version":1,"bindings":{}}]}]}]}
				""".formatted(type, function, edit.substring(edit.lastIndexOf('/') + 1));
		String id = call(ROOT + "/create", draft(0, body)).at("/summary/id").asString();
		String path = ROOT + "/" + id;
		http(context, path + "/run", null, 404);
		assertThat(call(ROOT + "/list?q=工作台&page=1&pageSize=20", null).get("total").asInt()).isOne();
		assertThat(call(path + "/function", execution(0, 1, object)).get("value").asString()).isEqualTo("ORIGINAL");
		String tampered = execution(0, 1, object).replace("}", ",\"inputs\":{\"key\":\"fake\"}}");
		http(context, path + "/function", tampered, 400);
		call(path + "/publish", version(1));
		assertThat(call(path + "/run", null).at("/summary/release").asLong()).isOne();
		assertThat(call(path + "/function", execution(1, 2, object)).get("value").asString()).isEqualTo("ORIGINAL");
		http(context, path + "/function", execution(1, 2, ""), 422);
		http(context, path + "/publish", version(1), 409);
		String second = body.replace("订单工作台", "跟进工作台").replace("$field.number", "draft");
		call(path + "/update", draft(2, second));
		http(context, path + "/function", execution(0, 2, object), 409);
		assertThat(call(path + "/function", execution(1, 2, object)).get("value").asString()).isEqualTo("ORIGINAL");
		assertThat(call(path + "/function", execution(0, 3, "")).get("value").asString()).isEqualTo("DRAFT");
		call(path + "/publish", version(3));
		http(context, path + "/function", execution(1, 2, object), 409);
		call(path + "/update", draft(4, second.replace("跟进工作台", "独立草稿")));
		call(path + "/rollback", "{\"version\":5,\"release\":1}");
		assertThat(call(path + "/detail", null).at("/definition/name").asString()).isEqualTo("独立草稿");
		assertThat(call(path + "/run", null).at("/definition/name").asString()).isEqualTo("订单工作台");
		assertThat(call(path + "/detail?release=2", null).at("/definition/name").asString()).isEqualTo("跟进工作台");
		assertThat(call(path + "/function", execution(3, 6, object)).get("value").asString()).isEqualTo("ORIGINAL");
		String copy = ROOT + "/" + call(path + "/copy", version(6)).at("/summary/id").asString();
		http(context, copy + "/run", null, 404);
		http(context, copy + "/delete", version(2), 409);
		http(context, copy + "/delete", version(1), 200);
		http(context, copy + "/detail", null, 404);
		call(path + "/update", draft(6, body.replace("$field.number", "$field.hidden")));
		http(context, path + "/publish", version(7), 422);
		assertThat(call(path + "/run", null).at("/summary/release").asLong()).isEqualTo(3);
		assertThat(db.fetchSingle("select count(*) from ont_logic_run where caller='WORKSHOP'").get(0, Long.class))
			.isEqualTo(5);
		verifyAccess(owner, path);
		http(context, edit + "/delete", version(1), 409);
		db.execute("""
				update ont_object_type set definition=jsonb_set(definition,'{properties,1,display}','"HIDDEN"')
				where id=cast(? as uuid)
				""", type);
		http(context, path + "/rollback", "{\"version\":7,\"release\":1}", 422);
		http(context, path + "/delete", version(7), 200);
		http(context, edit + "/delete", version(1), 200);
		http(context, path + "/run", null, 404);
		assertThat(db.fetch("""
				select operation from sys_change_audit_log where resource_type='WORKSHOP_APP'
				and resource_id=? and actor_subject=?
				""", id, owner.subject()).getValues(0, String.class)).containsExactlyInAnyOrder("CREATE", "PUBLISH",
				"UPDATE", "PUBLISH", "UPDATE", "ROLLBACK", "UPDATE", "DELETE");
	}

	/** 集合运算必须发生在分页之前，表达式中的字段沿用对象查询权限。 */
	private void verifySets(String type) {
		String path = "/api/object/instance/" + type + "/query";
		String query = """
				{"page":1,"pageSize":1,"sort":"number","descending":false,"filters":[],"search":"","expression":[
				{"operator":"MATCH","search":"original","filters":[]},
				{"operator":"MATCH","search":"second","filters":[]},
				{"operator":"UNION","search":"","filters":[]}]}
				""";
		var combined = call(path, query);
		assertThat(combined.get("total").asInt()).isEqualTo(2);
		assertThat(combined.get("items").size()).isEqualTo(1);
		assertThat(call(path, query.replace("UNION", "INTERSECT")).get("total").asInt()).isZero();
		assertThat(call(path, query.replace("UNION", "SUBTRACT")).at("/items/0/properties/number").asString())
			.isEqualTo("original");
		http(context, path, query.replace("UNION", "MATCH"), 422);
		String invalidFilter = """
				{"property":"unavailable","operator":"EQ","value":"test"}
				""";
		http(context, path, query.replace("\"search\":\"second\",\"filters\":[]",
				"\"search\":\"\",\"filters\":[" + invalidFilter + "]"), 422);
	}

	/** 在真实授权范围中验证多选空集、集合内检索、透视聚合及隐藏字段限制。 */
	private void verifyAnalysis(String type, String id) {
		String base = "/api/object/instance/" + type;
		String query = """
				{"page":1,"pageSize":1,"sort":"","descending":false,"filters":[],"search":"","expression":[
				{"operator":"MATCH","ids":[],"search":"","filters":[]}]}
				""";
		assertThat(call(base + "/query", query).get("total").asInt()).isZero();
		String one = query.replace("\"ids\":[]", "\"ids\":[\"" + id + "\"]");
		assertThat(call(base + "/query", one).at("/items/0/id").asString()).isEqualTo(id);
		assertThat(
				call(base + "/query", one.replace("\"sort\"", "\"keyword\":\"second\",\"sort\"")).get("total").asInt())
			.isZero();
		String request = """
				{"query":%s,"dimensions":["client"],"operator":"COUNT","measure":""}
				""".formatted(query.replace("\"ids\":[],", ""));
		String path = base + "/aggregate";
		assertThat(call(path, request).at("/0/value").asString()).isEqualTo("2");
		assertThat(call(path, request.replace("[\"client\"]", "[\"client\",\"number\"]")).size()).isEqualTo(2);
		http(context, path, request.replace("client", "unknown"), 422);
		String sum = request.replace("COUNT", "SUM")
			.replace("\"measure\":\"\"", "\"measure\":\"client\"")
			.replace("[\"client\"]", "[\"number\"]");
		http(context, path, sum, 422);
		db.execute(
				"""
						update ont_object_type set definition=jsonb_set(definition,'{properties,1,type}','"DECIMAL"') where id=?::uuid
						""",
				type);
		db.execute(
				"""
						update ont_object_instance set properties=jsonb_set(properties,'{client}','"12.30"') where type_id=?::uuid
						""",
				type);
		for (String op : List.of("SUM", "AVG", "MIN", "MAX")) {
			var groups = call(path, sum.replace("SUM", op));
			assertThat(groups.at("/0/value").asString()).isEqualTo("12.3");
		}
		db.execute(
				"""
						update ont_object_type set definition=jsonb_set(definition,'{properties,1,display}','"HIDDEN"') where id=?::uuid
						""",
				type);
		http(context, path, sum, 422);
		http(context, path, request, 422);
		db.execute(
				"""
						update ont_object_type set definition=jsonb_set(jsonb_set(definition,'{properties,1,type}','"STRING"'),'{properties,1,display}','"TEXT"') where id=?::uuid
						""",
				type);
		db.execute("update ont_object_instance set properties=properties-'client' where type_id=?::uuid", type);
	}

	/** 给另一个账户菜单和运行权限仍不能读取所有者的数据，撤权后直接请求被拒绝。 */
	private void verifyAccess(AuthenticatedIdentity actor, String path) {
		var other = new AuthenticatedIdentity(actor.issuer(), "selected", "selected");
		context.getBean(IdentityDirectoryService.class).syncVerifiedIdentity(other);
		var role = context.getBean(RoleManagementService.class)
			.createRole("application_reader", "应用用户", true, BusinessWriteFixtures.metadata());
		var permissions = context.getBean(RolePermissionService.class);
		permissions.grantRolePermissions(role.id(), List.of("workshop:app:read", "workshop:app:run"),
				BusinessWriteFixtures.metadata());
		context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(other.subject()), BusinessWriteFixtures.metadata());
		login.accept(other.subject());
		assertThat(call(ROOT + "/list", null).get("total").asInt()).isZero();
		http(context, path + "/run", null, 404);
		http(context, path + "/detail", null, 404);
		http(context, path + "/publish", version(7), 403);
		permissions.revokeRolePermissions(role.id(), List.of("workshop:app:run"), BusinessWriteFixtures.metadata());
		http(context, path + "/run", null, 403);
		login.accept(actor.subject());
	}

	/**
	 * @return 业务响应
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

	/**
	 * @return 函数组件调用，参数值由服务器读取
	 */
	private String execution(int release, int version, String object) {
		return JSON.writeValueAsString(
				Map.of("release", release, "version", version, "widgetId", "title", "objectId", object));
	}

	/**
	 * @return 版本命令
	 */
	private String version(int number) {
		return JSON.writeValueAsString(Map.of("version", number));
	}

	/**
	 * @return 草稿命令
	 */
	private String draft(int number, String body) {
		return JSON.writeValueAsString(Map.of("version", number, "definition", JSON.readTree(body)));
	}

}
