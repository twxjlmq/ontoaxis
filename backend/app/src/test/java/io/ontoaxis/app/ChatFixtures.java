package io.ontoaxis.app;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 问答的身份隔离、引用失效与版本复核。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ChatFixtures {

	private static final String CHAT = "/api/aip/chat";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	private final Consumer<String> login;

	/** 共用隔离库和登录切换入口。 */
	ChatFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
	}

	/** 模型使用测试替身。问答、版本检查、检索、撤销及回放走实际服务。 */
	void verify(AuthenticatedIdentity actor) {
		String article = call("/api/wiki/article/create", """
				{"version":0,"definition":{"title":"延期认定","aliases":[],"category":"RULE","topic":"履约",
				"body":"超过承诺时间即为延期","scope":"履约","source":"试运行规则","validFrom":"","validUntil":"",
				"references":[]}}
				""").at("/summary/id").asString();
		String source = "/api/wiki/article/" + article;
		call(source + "/submit", "{\"version\":1,\"comment\":\"\"}");
		call(source + "/publish", "{\"version\":2,\"comment\":\"核实\"}");
		String id = call(CHAT + "/create", "{\"title\":\"履约咨询\"}").at("/summary/id").asString();
		String path = CHAT + "/" + id;
		verifyTools(path);
		verifyAction(actor, path, article);
		String search = """
				{"version":1,"question":"如何判定？","keyword":"延期","references":[],"providerId":"",
				"providerVersion":0,"model":"","confirmed":false}
				""";
		var result = call(path + "/ask", search);
		assertThat(result.at("/messages/0/citations/0/id").asString()).isEqualTo(article);
		assertThat(result.at("/messages/0/citations/0/release").asLong()).isOne();
		http(this.context, path + "/ask", search, 409);
		String ask = """
				{"version":2,"question":"简述口径","keyword":"","references":[{"id":"%s","release":1}],
				"providerId":"fe2e723c-7844-409d-93e9-bc89ce78b790","providerVersion":1,"model":"test",
				"confirmed":true}
				""".formatted(article);
		http(this.context, path + "/ask", ask.replace("true", "false"), 422);
		var answer = call(path + "/ask", ask);
		assertThat(answer.at("/messages/1/answer").asString()).isEqualTo("模拟回答");
		checkIsolation(actor, path);
		String derived = candidate("CHAT", answer.at("/messages/1/id").asString(), "会话案例");
		var material = candidate("TEXT", "", "履约指引");
		assertThat(material).isNotEqualTo(derived);
		call(source + "/retire", "{\"version\":3,\"comment\":\"停用\"}");
		http(this.context, "/api/wiki/article/" + derived + "/detail", null, 404);
		var history = call(path + "/detail", null);
		assertThat(history.toString()).doesNotContain("模拟回答", "延期认定", "超过承诺时间即为延期");
		assertThat(history.at("/messages/0/status").asString()).isEqualTo("UNAVAILABLE");
		assertThat(history.at("/messages/1/status").asString()).isEqualTo("UNAVAILABLE");
		http(this.context, path + "/delete", "{\"version\":3}", 200);
		http(this.context, path + "/detail", null, 404);
	}

	/** 通过会话调用对象、关联和固定版本函数，验证筛选条件会传递到集合计算。 */
	private void verifyTools(String path) {
		var db = this.context.getBean(DSLContext.class);
		String orders = ObjectLinkFixtures.type(this.context, "ChatOrder");
		String clients = ObjectLinkFixtures.type(this.context, "ChatClient");
		String order = ObjectLinkFixtures.instance(db, orders, "ORDER-1", "alice");
		ObjectLinkFixtures.instance(db, orders, "ORDER-2", "");
		String alice = ObjectLinkFixtures.instance(db, clients, "alice", "");
		String query = """
				{"search":"ORDER-1","sort":"","descending":false,"filters":[],"page":1,"pageSize":10}
				""";
		var objects = call(path + "/objects/" + orders, query);
		assertThat(objects.get("total").asInt()).isOne();
		assertThat(objects.at("/items/0/id").asString()).isEqualTo(order);
		String link = call("/api/object/link/create",
				"""
						{"version":0,"definition":{"code":"ChatOrderClient","forwardName":"所属客户","reverseName":"订单","description":"",
						"mode":"FOREIGN_KEY","cardinality":"MANY_TO_ONE","sourceTypeId":"%s","targetTypeId":"%s",
						"sourceField":"client","targetField":"number","datasetId":"","revision":0,"attributes":{}}}
						"""
					.formatted(orders, clients))
			.get("id")
			.asString();
		call("/api/object/link/" + link + "/sync", """
				{"version":1,"runId":"%s","preview":false}
				""".formatted(UUID.randomUUID()));
		var links = call(path + "/links/" + link, """
				{"objectId":"%s","page":1,"pageSize":10}
				""".formatted(order));
		assertThat(links.at("/items/0/targetId").asString()).isEqualTo(alice);
		var function = call("/api/logic/function/create", """
				{"version":0,"definition":{"code":"ChatOrderCount","name":"订单数量","description":"",
				"inputs":[{"name":"orders","type":"OBJECT_SET","typeId":"%s","description":""}],
				"blocks":[{"name":"current","operator":"SET_COUNT","arguments":[{"kind":"REF","value":"orders"}]}],
				"outputType":"NUMBER","tests":[]}}
				""".formatted(orders)).at("/summary/id").asString();
		call("/api/logic/function/" + function + "/publish", "{\"version\":1}");
		String body = """
				{"release":1,"inputs":{},"objectSets":{"orders":%s}}
				""".formatted(query);
		var result = call(path + "/function/" + function, body);
		assertThat(result.get("value").asString()).isEqualTo("1");
		candidate("LOGIC", result.at("/run/id").asString(), "筛选计算");
		assertThat(call("/api/logic/function/" + function + "/runs", null).at("/items/0/caller").asString())
			.isEqualTo("AIP");
		assertThat(call(path + "/detail", null).get("messages").size()).isZero();
	}

	/** 建议不会提前写入。一次确认只产生一个对象，受审批约束的修改只产生一个待办。 */
	private void verifyAction(AuthenticatedIdentity actor, String path, String article) {
		var actions = new ActionFixtures(this.context, this.login);
		actions.prepareReviewer(actor, "selected");
		String type = ObjectLinkFixtures.type(this.context, "ReviewOrder");
		String create = actions.define("ChatCreate", "CREATE", type, "", "", "");
		String action = path + "/action" + create.substring(create.lastIndexOf('/'));
		String proposal = """
				{"request":%s,"references":[{"id":"%s","release":1}]}
				""".formatted(actions.request("", 0, Map.of("number", "AIP-1")), article);
		var preview = call(action + "/preview", proposal);
		assertThat(preview.at("/result/after/number").asString()).isEqualTo("AIP-1");
		String confirm = """
				{"token":"%s","proposal":%s,"confirmed":true}
				""".formatted(preview.get("token").asString(), proposal);
		String other = call(CHAT + "/create", "{\"title\":\"另一会话\"}").at("/summary/id").asString();
		http(this.context, action.replace(path, CHAT + "/" + other) + "/confirm", confirm, 409);
		http(this.context, action + "/confirm", confirm.replace("true", "false"), 422);
		http(this.context, action + "/confirm", confirm.replace("AIP-1", "AIP-2"), 409);
		var db = this.context.getBean(DSLContext.class);
		db.execute("update ont_aip_confirmation set expires_at=now()-interval '1 minute' where request_id=?",
				UUID.fromString(JSON.readTree(proposal).at("/request/requestId").asString()));
		http(this.context, action + "/confirm", confirm, 409);
		var refreshed = call(action + "/preview", proposal).get("token").asString();
		http(this.context, action + "/confirm", confirm, 409);
		confirm = confirm.replace(preview.get("token").asString(), refreshed);
		var run = call(action + "/confirm", confirm);
		assertThat(run.get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(call(action + "/confirm", confirm)).isEqualTo(run);
		candidate("ACTION", run.get("id").asString(), "订单创建");
		String object = run.at("/result/objectId").asString();
		String edit = actions.define("ChatEdit", "EDIT", type, "", "selected", "");
		String review = path + "/action" + edit.substring(edit.lastIndexOf('/'));
		String change = """
				{"request":%s,"references":[]}
				""".formatted(actions.request(object, 1, Map.of("client", "approved")));
		var token = call(review + "/preview", change).get("token").asString();
		String pending = """
				{"token":"%s","proposal":%s,"confirmed":true}
				""".formatted(token, change);
		var waiting = call(review + "/confirm", pending);
		assertThat(waiting.get("status").asString()).isEqualTo("PENDING");
		assertThat(call(review + "/confirm", pending)).isEqualTo(waiting);
		http(this.context, "/api/wiki/article/source", """
				{"kind":"ACTION","sourceId":"%s","text":""}
				""".formatted(waiting.get("id").asString()), 404);
		assertThat(
				call("/api/object/instance/" + type + "/" + object + "/detail", null).at("/instance/version").asLong())
			.isOne();
	}

	/** 预览授权的来源，验证提炼和重复提交都不能直接生成正式知识。 */
	private String candidate(String kind, String sourceId, String title) {
		boolean model = "TEXT".equals(kind);
		String text = model ? "发货后超过承诺日期的订单需单独核查。" : "";
		var source = call("/api/wiki/article/source", """
				{"kind":"%s","sourceId":"%s","text":"%s"}
				""".formatted(kind, sourceId, text));
		assertThat(source.get("excerpt").asString()).isNotBlank();
		String body = """
				{"kind":"%s","sourceId":"%s","sourceVersion":%d,"text":"%s","title":"%s","topic":"履约",
				"category":"CASE","notes":"请根据约定核对状态","providerId":"%s","providerVersion":%d,"model":"%s","confirmed":%s}
				"""
			.formatted(kind, sourceId, source.get("version").asLong(), text, title,
					model ? "fe2e723c-7844-409d-93e9-bc89ce78b790" : "", model ? 1 : 0, model ? "test" : "", model);
		String endpoint = "/api/wiki/article/candidate";
		if (model)
			http(this.context, endpoint, body.replace("true", "false"), 422);
		var created = call(endpoint, body);
		assertThat(created.get("duplicate").asBoolean()).isFalse();
		assertThat(created.at("/article/summary/status").asString()).isEqualTo("DRAFT");
		assertThat(created.at("/article/origin/kind").asString()).isEqualTo(kind);
		String id = created.at("/article/summary/id").asString();
		var again = call(endpoint, body);
		assertThat(again.get("duplicate").asBoolean()).isTrue();
		assertThat(again.at("/article/summary/id").asString()).isEqualTo(id);
		if (model) {
			assertThat(created.at("/article/definition/body").asString()).contains("模拟回答");
			http(this.context, endpoint, body.replace(text, "同名但内容不同的另一个来源。"), 409);
		}
		return id;
	}

	/** 同一签发方的第二位有查看权限的用户也不能看到会话。 */
	private void checkIsolation(AuthenticatedIdentity actor, String path) {
		var other = new AuthenticatedIdentity(actor.issuer(), "second", "second");
		this.context.getBean(IdentityDirectoryService.class).syncVerifiedIdentity(other);
		var role = this.context.getBean(RoleManagementService.class)
			.createRole("chat_reader", "会话读者", true, BusinessWriteFixtures.metadata());
		this.context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(), List.of("aip:chat:read"), BusinessWriteFixtures.metadata());
		this.context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(other.subject()), BusinessWriteFixtures.metadata());
		this.login.accept(other.subject());
		assertThat(call(CHAT + "/list", null).get("total").asInt()).isZero();
		http(this.context, path + "/detail", null, 404);
		this.login.accept(actor.subject());
	}

	/** 解析正常的管理端响应。 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(this.context, path, body, 200)).get("data");
	}

}
