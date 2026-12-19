package io.ontoaxis.app;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 在隔离数据库上验证助手修订、正式发布和身份边界，模型使用无网络测试替身。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AgentFixtures {

	private static final String ROOT = "/api/aip/agent";

	private static final String FIRST = "{\"version\":1}";

	private static final String SECOND = "{\"version\":2}";

	private static final String THIRD = "{\"version\":3}";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	private final Consumer<String> login;

	/** 复用测试主体和已注册的真实接口。 */
	AgentFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
	}

	/**
	 * @param actor 首次创建的助手负责人
	 */
	void verify(AuthenticatedIdentity actor) {
		String body = """
				{"version":0,"note":"初稿","definition":{"name":"履约助手","description":"测试","avatar":"📦",
				"instructions":"初始指令","placeholder":"输入问题","temperature":0,"providerId":"","providerVersion":0,
				"model":"","starters":["订单如何处理？"],"references":[],"variables":[],"tools":[]}}
				""";
		String path = ROOT + "/" + call(ROOT + "/create", body).at("/summary/id").asString();
		assertThat(call(ROOT + "/list?recent=true", null).get("total").asLong()).isZero();
		http(context, path + "/open", "{}", 200);
		assertThat(call(ROOT + "/list?recent=true", null).get("total").asLong()).isOne();
		assertThat(call(ROOT + "/list?published=true", null).get("total").asLong()).isZero();
		http(context, path + "/publish", FIRST, 422);
		http(context, path + "/detail?release=1", null, 404);
		String type = ObjectLinkFixtures.type(context, "AgentOrder");
		String setId = call("/api/object/set/create", """
				{"typeId":"%s","name":"订单","kind":"DYNAMIC","description":"","version":0,
				"query":{"search":"","filters":[],"sort":"","descending":false,"page":1,"pageSize":20},"ids":[]}
				""".formatted(type)).at("/summary/id").asString();
		String variables = """
				"variables":[{"name":"订单","description":"","kind":"OBJECT_SET","value":"","visible":true,
				"objectTypeId":"%s","setId":"%s","setVersion":1},
				            {"name":"编号","description":"","kind":"STRING","value":"","visible":true,
				            "objectTypeId":"","setId":"","setVersion":0},
				            {"name":"隐藏","description":"","kind":"STRING","value":"仅函数","visible":false,
				            "objectTypeId":"","setId":"","setVersion":0}]
				""".formatted(type, setId);
		String model = body.replace("\"providerId\":\"\"", "\"providerId\":\"fe2e723c-7844-409d-93e9-bc89ce78b790\"")
			.replace("\"model\":\"\"", "\"model\":\"test\"")
			.replace("\"version\":0", "\"version\":1");
		String revision = model.replace("\"variables\":[]", variables);
		call(path + "/update", revision);
		http(context, path + "/update", revision, 409);
		assertThat(call(path + "/publish", SECOND).at("/summary/release").asLong()).isEqualTo(2);
		http(context, path + "/publish", SECOND, 409);
		call(path + "/update", model.replace("\"version\":1", "\"version\":2").replace("初始指令", "再次修订"));
		assertThat(call(path + "/detail?release=2", null).at("/definition/instructions").asString()).isEqualTo("初始指令");
		assertThat(call(path + "/detail", null).at("/definition/instructions").asString()).isEqualTo("再次修订");
		assertThat(call(path + "/detail?version=1", null).at("/summary/note").asString()).isEqualTo("初稿");
		assertThat(call(path + "/versions?pageSize=2", null).get("total").asLong()).isEqualTo(3);
		http(context, path + "/detail?release=3", null, 404);
		assertThat(call(ROOT + "/list?published=true", null).at("/items/0/version").asLong()).isEqualTo(2);
		call(path + "/publish", THIRD);
		http(context, path + "/detail?release=2", null, 200);
		String deleteSet = "/api/object/set/" + setId + "/delete";
		http(context, deleteSet, FIRST, 409);
		verifyFunction(path);
		verifyWorkshop(path);
		verifyIsolation(actor, path);
		http(context, path + "/delete", SECOND, 409);
		http(context, path + "/delete", THIRD, 200);
		http(context, path + "/detail?release=2", null, 404);
		http(context, deleteSet, FIRST, 200);
	}

	/** 启用状态只属于已指定的正式版本，函数不接受试聊定义、隐藏参数或隐式留存。 */
	private void verifyFunction(String path) {
		String function = path + "/function";
		String run = function + "/call";
		String configure = function + "/configure";
		String enable = "{\"release\":2,\"enabled\":true}";
		String request = """
				{"requestId":"%s","sessionId":"%s","release":2,"question":"查询订单",
				"history":[],"variables":{"编号":"NO42"},"confirmed":true,"nativeTools":false}
				""".formatted(UUID.randomUUID(), UUID.randomUUID());
		http(context, function + "?release=0", null, 422);
		http(context, function + "?release=1", null, 404);
		var signature = call(function + "?release=2", null);
		assertThat(signature.get("enabled").asBoolean()).isFalse();
		assertThat(signature.get("inputs").size()).isOne();
		assertThat(signature.at("/inputs/0").asString()).isEqualTo("编号");
		http(context, run, request, 409);
		assertThat(call(configure, enable).get("enabled").asBoolean()).isTrue();
		assertThat(call(function + "?release=3", null).get("enabled").asBoolean()).isFalse();
		http(context, run, request.replace("编号", "隐藏"), 422);
		http(context, run, request.replace("\"confirmed\":true", "\"confirmed\":false"), 422);
		http(context, run, request.replace("\"history\"", "\"keepHistory\":true,\"history\""), 422);
		var answer = call(run, request);
		assertThat(answer.get("answer").asString()).isEqualTo("模拟回答");
		assertThat(answer.get("variables").size()).isOne();
		assertThat(answer.at("/variables/编号").asString()).isEqualTo("NO42");
		verifyEval(path + "/evals");
		new MixedEvalSuiteFixtures(context).verify(path);
		AutomationAgentFixtures.verify(context, path);
		http(context, run, request, 409);
		assertThat(call(configure, enable.replace("true", "false")).get("enabled").asBoolean()).isFalse();
		http(context, run,
				request.replace(JSON.readTree(request).get("requestId").asString(), UUID.randomUUID().toString()), 409);
	}

	/** 固定测试集复用正式助手，旧集与未经确认的请求不能触发外发。 */
	private void verifyEval(String endpoint) {
		assertThat(call(endpoint, null).at("/version").asLong()).isZero();
		String suite = """
				{"name":"订单检查","version":0,"cases":[{"question":"订单状态","expected":"模拟","requiredTool":"","forbiddenTool":"","requireCitation":false},{"question":"订单依据","expected":"文字不会匹配","requiredTool":"","forbiddenTool":"","requireCitation":true}]}
				""";
		assertThat(call(endpoint, suite).get("version").asLong()).isOne();
		http(context, endpoint, suite, 409);
		String body = """
				{"version":1,"release":2,"confirmed":true,"pricePerCall":0.02}
				""";
		http(context, endpoint + "/run", body.replace("true", "false"), 422);
		http(context, endpoint + "/run", body.replace("version\":1", "version\":2"), 409);
		var record = call(endpoint + "/run", body).at("/runs/0");
		assertThat(record.at("/results/0/status").asString()).isEqualTo("PASSED");
		assertThat(record.at("/results/0/modelCalls").asInt()).isPositive();
		assertThat(record.at("/results/1/status").asString()).isEqualTo("FAILED");
		assertThat(record.toString()).doesNotContain("模拟回答", "订单依据");
		String root = endpoint.substring(0, endpoint.lastIndexOf('/'));
		String trace = root + "/runs/" + record.at("/results/0/requestId").asString() + "/trace";
		assertThat(call(trace, null).at("/spans/0/kind").asString()).isEqualTo("AGENT");
		var retry = call(endpoint + "/run",
				body.replace("\"version\":1", "\"caseNumber\":2,\"iterations\":3,\"version\":1"))
			.at("/runs/0/results");
		assertThat(retry.size()).isEqualTo(3);
		assertThat(retry.at("/0/caseNumber").asInt()).isEqualTo(2);
		assertThat(retry.at("/2/iteration").asInt()).isEqualTo(3);
		assertThat(retry.at("/0/requestId").asString()).isNotEqualTo(retry.at("/1/requestId").asString());
		http(context, endpoint + "/run", body.replace("\"version\":1", "\"iterations\":4,\"version\":1"), 422);
		http(context, endpoint + "/run", body.replace("\"version\":1", "\"caseNumber\":3,\"version\":1"), 422);
		http(context, endpoint, suite.replace("\"version\":0", "\"version\":1")
			.replace("\"expected\":\"模拟\"", "\"matchMode\":\"REGEX\",\"expected\":\"[\""), 422);
		// 模型返回空正文时记录失败请求，后续独立用例仍能运行。
		String edited = suite.replace("\"version\":0", "\"version\":1").replace("订单状态", "test:");
		call(endpoint, edited);
		var errorRun = call(endpoint + "/run", body.replace("\"version\":1", "\"version\":2")).at("/runs/0/results");
		assertThat(errorRun.at("/0/status").asString()).isEqualTo("ERROR");
		assertThat(errorRun.at("/0/errorCode").asString()).isEqualTo("AGENT_REPLY");
		assertThat(errorRun.at("/0/modelCalls").asInt()).isOne();
		assertThat(errorRun.at("/0/steps").toString()).contains("MODEL");
		assertThat(errorRun.at("/1/status").asString()).isEqualTo("FAILED");
		var failedTrace = call(root + "/runs/" + errorRun.at("/0/requestId").asString() + "/trace", null);
		assertThat(failedTrace.at("/spans/0/errorCode").asString()).isEqualTo("AGENT_REPLY");
		// 三条用例各跑三次，覆盖升级前仅允许八条结果的数据库约束。
		var three = JSON.readTree(suite).deepCopy();
		((tools.jackson.databind.node.ObjectNode) three).put("version", 2);
		((tools.jackson.databind.node.ArrayNode) three.get("cases")).add(three.at("/cases/0").deepCopy());
		call(endpoint, three.toString());
		var batch = call(endpoint + "/run", body.replace("\"version\":1", "\"version\":3,\"iterations\":3"))
			.at("/runs/0/results");
		assertThat(batch.size()).isEqualTo(9);
		assertThat(batch.at("/8/caseNumber").asInt()).isEqualTo(3);
		assertThat(batch.at("/8/iteration").asInt()).isEqualTo(3);

	}

	/** 发布后仍可使用助手旧版。拒绝隐藏值及集合覆盖，运行中的应用保护正式助手。 */
	private void verifyWorkshop(String agent) {
		String id = agent.substring(agent.lastIndexOf('/') + 1);
		String root = "/api/workshop/app";
		String body = """
				{"version":0,"definition":{"name":"助手工作台","description":"",
				"variables":[{"id":"order","name":"编号","kind":"STRING","typeId":"","value":"NO123"},
				{"id":"answer","name":"结果","kind":"STRING","typeId":"","value":""}],
				"pages":[{"id":"home","name":"主页","sections":[{"id":"main","name":"订单","columns":1,"widgets":[
				{"id":"assistant","name":"订单助手","kind":"AGENT","source":"","fields":[],"text":"",
				"refId":"%s","version":2,"bindings":{"编号":"$var.order"},"resultVariable":"answer"}]}]}]}}
				""".formatted(id);
		for (String key : List.of("订单", "隐藏")) {
			String invalid = body.replace("\"编号\":\"$var.order\"", "\"" + key + "\":\"$var.order\"");
			String draft = root + "/" + call(root + "/create", invalid).at("/summary/id").asString();
			http(context, draft + "/publish", FIRST, 422);
			http(context, draft + "/delete", FIRST, 200);
		}
		String appId = call(root + "/create", body).at("/summary/id").asString();
		String app = root + "/" + appId;
		call(app + "/publish", FIRST);
		var published = call(app + "/run", null).at("/definition/pages/0/sections/0/widgets/0");
		assertThat(published.get("kind").asString()).isEqualTo("AGENT");
		assertThat(published.get("version").asLong()).isEqualTo(2);
		verifyComponentExecution(appId, agent, id);
		http(context, agent + "/delete", THIRD, 409);
		http(context, app + "/delete", SECOND, 200);
	}

	/** 无效绑定不能消耗请求号。正式调用仅从真实发布应用创建父段，并保留模型子段。 */
	private void verifyComponentExecution(String appId, String agent, String id) {
		String requestId = UUID.randomUUID().toString();
		String request = """
				{"requestId":"%s","sessionId":"%s","release":2,"question":"查询订单",
				"history":[],"variables":{"编号":"NO123"},"confirmed":true,"nativeTools":false,
				"origin":{"appId":"%s","release":1,"widgetId":"assistant"}}
				""".formatted(requestId, UUID.randomUUID(), appId);
		http(context, agent + "/run", request.replace("assistant", "missing"), 409);
		http(context, agent + "/run", request.replace("\"release\":1", "\"release\":2"), 409);
		assertThat(call(agent + "/run", request).get("answer").asString()).isEqualTo("模拟回答");
		var spans = call("/api/aip/observability/traces/lookup?kind=AGENT&resourceId=" + id + "&requestId=" + requestId,
				null)
			.get("spans");
		assertThat(spans.at("/0/kind").asString()).isEqualTo("WORKSHOP");
		assertThat(spans.at("/0/resourceId").asString()).isEqualTo(appId);
		assertThat(spans.at("/1/kind").asString()).isEqualTo("AGENT");
		assertThat(spans.at("/1/parentId").asString()).isEqualTo(spans.at("/0/id").asString());
		assertThat(spans.at("/2/kind").asString()).isEqualTo("MODEL");
		assertThat(spans.at("/2/parentId").asString()).isEqualTo(spans.at("/1/id").asString());
	}

	/** 即使有查看入口，其他主体仍不能读取本人发布版本。 */
	private void verifyIsolation(AuthenticatedIdentity actor, String path) {
		var other = new AuthenticatedIdentity(actor.issuer(), "second", "second");
		context.getBean(IdentityDirectoryService.class).syncVerifiedIdentity(other);
		var role = context.getBean(RoleManagementService.class)
			.createRole("agent_reader", "助手读者", true, BusinessWriteFixtures.metadata());
		context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(), List.of("aip:agent:read"), BusinessWriteFixtures.metadata());
		context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(other.subject()), BusinessWriteFixtures.metadata());
		login.accept(other.subject());
		assertThat(call(ROOT + "/list", null).get("total").asLong()).isZero();
		http(context, path + "/detail?release=2", null, 404);
		http(context, path + "/evals", null, 404);
		http(context, path + "/function?release=2", null, 404);
		http(context, path + "/function/configure", "{\"release\":2,\"enabled\":true}", 403);
		http(context, path + "/versions", null, 404);
		http(context, path + "/open", "{}", 404);
		http(context, path + "/publish", THIRD, 403);
		login.accept(actor.subject());
	}

	/** 解析成功响应。 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

}
