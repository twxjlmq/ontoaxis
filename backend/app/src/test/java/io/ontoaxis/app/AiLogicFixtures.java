package io.ontoaxis.app;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import io.ontoaxis.aip.service.impl.AiLogicService;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 通过实际 PostgreSQL 验证 AI 函数工作稿、发布快照和调用边界。模型只用本地测试替身。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AiLogicFixtures {

	private static final String ROOT = "/api/aip/logic";

	private static final String FAILED_TRIAL = "56d47f59-b1cb-4bf2-85e5-a97a54eb77c4";

	private static final String FIRST = "{\"version\":1}";

	private static final String SECOND = "{\"version\":2}";

	private static final String THIRD = "{\"version\":3}";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	private final Consumer<String> login;

	/** 使用已初始化的负责人身份。 */
	AiLogicFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
	}

	/** 新建仅含名称的工作稿，保存新版本不覆盖已发布定义。 */
	void verify() {
		var actor = context.getBean(CurrentIdentityProvider.class).getCurrentIdentity();
		String empty = """
				{"name":"发货","description":"shipment","inputs":[],"blocks":[],"output":"","outputType":"STRING"}
				""";
		String constant = """
				{"name":"发货","description":"shipment","inputs":[],"blocks":[
				{"kind":"VARIABLE","name":"status","prompt":"已发货","resourceId":"","version":0,"model":"","bindings":{}}],
				"output":"status","outputType":"STRING"}
				""";
		String id = call(ROOT + "/create", create(empty)).at("/summary/id").asString();
		String path = ROOT + "/" + id;
		assertThat(call(ROOT + "/list?keyword=SHIP", null).get("total").asLong()).isOne();
		assertThat(call(path + "/detail", null).at("/summary/audit/creatorId").asString()).isEqualTo(actor.subject());
		http(context, path + "/publish", FIRST, 422);
		String save = """
				{"version":1,"definition":%s,"note":"可用"}
				""".formatted(constant);
		call(path + "/update", save);
		http(context, path + "/update", save, 409);
		http(context, path + "/publish", FIRST, 409);
		assertThat(call(path + "/publish", SECOND).at("/summary/published").asBoolean()).isTrue();
		http(context, path + "/publish", SECOND, 409);
		String update = save.replace("\"version\":1", "\"version\":2").replace("已发货", "已签收");
		var working = call(path + "/update", update);
		assertThat(working.at("/summary/version").asLong()).isEqualTo(3);
		assertThat(working.at("/summary/release").asLong()).isEqualTo(2);
		assertThat(working.at("/summary/published").asBoolean()).isFalse();
		assertThat(call(path + "/detail?version=1", null).at("/definition/blocks").size()).isZero();
		assertThat(call(path + "/versions?page=2&pageSize=1", null).at("/items/0/published").asBoolean()).isTrue();
		assertThat(context.getBean(AiLogicService.class).published(actor, id, 0).summary().version()).isEqualTo(2);
		verifyExecution(path, constant);
		new AiLogicEvalFixtures(context).verify(path);
		verifyIsolation(actor, path);
		http(context, path + "/delete", SECOND, 409);
		http(context, path + "/delete", THIRD, 200);
		http(context, path + "/detail?version=2", null, 404);
		assertThat(call(ROOT + "/list", null).get("total").asLong()).isZero();
		verifyConcurrentSave(actor, empty);
		verifyAssistant();
	}

	/** 两个编辑器从同一修订保存，只允许一个成功写入下一版。 */
	private void verifyConcurrentSave(AuthenticatedIdentity actor, String empty) {
		String id = call(ROOT + "/create", create(empty)).at("/summary/id").asString();
		var service = context.getBean(AiLogicService.class);
		var definition = service.detail(actor, id, 0).definition();
		var start = new CyclicBarrier(2);
		Callable<Integer> save = () -> {
			start.await(10, TimeUnit.SECONDS);
			try {
				service.save(actor, id, 1, definition, "并发保存");
				return 200;
			}
			catch (BusinessException error) {
				return error.status();
			}
		};
		try (var pool = Executors.newFixedThreadPool(2)) {
			var first = pool.submit(save);
			var second = pool.submit(save);
			assertThat(List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)))
				.containsExactlyInAnyOrder(200, 409);
		}
		catch (Exception error) {
			throw new AssertionError("并发保存时出现异常", error);
		}
		assertThat(service.versions(actor, id, 1, 10, false).total()).isEqualTo(2);
		service.delete(actor, id, 2);
	}

	/** 同一个已发布编排在执行时也必须重新核对外部助手的开放状态。 */
	private void verifyAssistant() {
		String agents = "/api/aip/agent";
		String assistant = """
				{"version":0,"note":"","definition":{"name":"进度助手","description":"","avatar":"📦",
				"instructions":"根据提问回答","placeholder":"","temperature":0,
				"providerId":"fe2e723c-7844-409d-93e9-bc89ce78b790","providerVersion":0,
				"model":"test","starters":[],"references":[],"variables":[],"tools":[]}}
				""";
		String agentId = call(agents + "/create", assistant).at("/summary/id").asString();
		String agent = agents + "/" + agentId;
		call(agent + "/publish", FIRST);
		String configure = agent + "/function/configure";
		String enabled = "{\"release\":1,\"enabled\":true}";
		String definition = """
				{"name":"进度说明","description":"","inputs":["request"],"blocks":[
				{"kind":"AGENT","name":"reply","prompt":"","resourceId":"%s","version":1,"model":"","bindings":{"question":"request"}}],
				"output":"reply","outputType":"STRING"}
				"""
			.formatted(agentId);
		String path = ROOT + "/" + call(ROOT + "/create", create(definition)).at("/summary/id").asString();
		String run = """
				{"release":1,"inputs":{"request":"进度如何？"},"confirmed":true}
				""";
		http(context, path + "/publish", FIRST, 409);
		call(configure, enabled);
		call(path + "/publish", FIRST);
		var response = call(path + "/run", run);
		assertThat(response.at("/value").asString()).isEqualTo("模拟回答");
		var spans = call(path + "/runs/" + response.get("requestId").asString() + "/trace", null).get("spans");
		assertThat(spans.toString()).contains("MODEL").doesNotContain("进度如何", "模拟回答");
		assertThat(spans.at("/2/name").asString()).isEqualTo("reply");
		// 复制的助手调用仍显示在主 Trace 中，模型用量只归属子助手。
		String observed = "/api/aip/observability/executions";
		assertThat(call(observed + "?kind=AI_LOGIC&keyword=" + response.get("requestId").asString(), null)
			.at("/summary/calls")
			.asInt()).isZero();
		assertThat(call(observed + "?kind=AGENT&resourceId=" + agentId, null).at("/summary/calls").asInt()).isOne();
		assertThat(spans.at("/3/parentId").asInt()).isEqualTo(spans.at("/2/id").asInt());
		http(context, agent + "/delete", FIRST, 409);
		call(configure, enabled.replace("true", "false"));
		http(context, path + "/run", run, 409);
		http(context, path + "/delete", FIRST, 200);
		http(context, agent + "/delete", FIRST, 200);
	}

	/** 试跑使用临时输入，正式调用仅接受已发布版本。 */
	private void verifyExecution(String path, String definition) {
		String run = path + "/run";
		String trial = """
				{"release":0,"definition":%s,"inputs":{},"confirmed":true}
				""".formatted(definition.replace("已发货", "试跑"));
		String production = "{\"release\":2,\"inputs\":{},\"confirmed\":true}";
		var preview = call(run, trial);
		assertThat(preview.get("value").asString()).isEqualTo("试跑");
		var trace = call(path + "/runs/" + preview.get("requestId").asString() + "/trace", null);
		assertThat(trace.at("/release").asLong()).isZero();
		assertThat(trace.at("/spans/2/kind").asString()).isEqualTo("VARIABLE");
		assertThat(trace.at("/spans/2/parentId").asInt()).isOne();
		assertThat(trace.at("/spans/4/kind").asString()).isEqualTo("OUTPUT");
		String invalid = trial.replace("STRING", "NUMBER")
			.replace("\"inputs\":", "\"requestId\":\"" + FAILED_TRIAL + "\",\"inputs\":");
		http(context, run, invalid, 422);
		http(context, run, invalid, 409);
		var failed = call(path + "/runs/" + FAILED_TRIAL + "/trace", null);
		assertThat(failed.get("status").asString()).isEqualTo("FAILED");
		assertThat(failed.at("/spans/4/errorCode").asString()).isEqualTo("AI_LOGIC_INVALID");
		assertThat(failed.at("/spans/4/inputs/0").asString()).isEqualTo("status");
		var page = call(path + "/runs?page=1&pageSize=1", null);
		assertThat(page.get("total").asLong()).isEqualTo(2);
		assertThat(page.at("/items/0/audit/creatorId").asString()).isNotBlank();
		assertThat(page.toString()).doesNotContain("spans", "试跑", "已发货");
		assertThat(call(run, production).get("value").asString()).isEqualTo("已发货");
		http(context, run, trial.replace("\"release\":0", "\"release\":2"), 422);
		http(context, run, production.replace("true", "false"), 422);
		http(context, run, production.replace("2", "3"), 404);
		call(path + "/publish", THIRD);
		assertThat(call(run, production).get("value").asString()).isEqualTo("已发货");
		assertThat(call(run, production.replace("2", "3")).get("value").asString()).isEqualTo("已签收");
	}

	/** 查看权限不授予跨主体访问工作稿、历史和执行的能力。 */
	private void verifyIsolation(AuthenticatedIdentity actor, String path) {
		var other = new AuthenticatedIdentity(actor.issuer(), "logic_reader", "logic_reader");
		context.getBean(IdentityDirectoryService.class).syncVerifiedIdentity(other);
		var role = context.getBean(RoleManagementService.class)
			.createRole("ai_logic_reader", "AI 函数读者", true, BusinessWriteFixtures.metadata());
		context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(), List.of("aip:logic:read"), BusinessWriteFixtures.metadata());
		context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(other.subject()), BusinessWriteFixtures.metadata());
		login.accept(other.subject());
		try {
			assertThat(call(ROOT + "/list", null).get("total").asLong()).isZero();
			http(context, path + "/detail?version=2", null, 404);
			http(context, path + "/versions", null, 404);
			http(context, path + "/evals", null, 404);
			http(context, path + "/runs", null, 404);
			http(context, path + "/runs/" + FAILED_TRIAL + "/trace", null, 404);
			http(context, path + "/delete", THIRD, 403);
			http(context, path + "/run", "{\"release\":2,\"inputs\":{},\"confirmed\":true}", 403);
		}
		finally {
			login.accept(actor.subject());
		}
	}

	private static String create(String definition) {
		return "{\"note\":\"初稿\",\"definition\":" + definition + "}";
	}

	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

}
