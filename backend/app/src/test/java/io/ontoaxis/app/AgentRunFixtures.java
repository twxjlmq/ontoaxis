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
 * 使用模型替身和真实 PostgreSQL 验证正式答复、试聊、反馈及人工转入边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AgentRunFixtures {

	private static final String API = "/api/aip/agent";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	private final Consumer<String> login;

	/**
	 * @param context 隔离的业务库和应用服务
	 * @param login 切换请求身份
	 */
	AgentRunFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
	}

	/**
	 * @param actor 当前助手所有者
	 */
	void verify(AuthenticatedIdentity actor) {
		var actions = new ActionFixtures(this.context, this.login);
		String type = ObjectLinkFixtures.type(this.context, "AgentOrder");
		String action = actions.define("AgentCreate", "CREATE", type, "", "", "");
		String actionId = action.substring(action.lastIndexOf('/') + 1);
		String article = call("/api/wiki/article/create",
				"""
						{"version":0,"definition":{"title":"订单核对","aliases":[],"category":"RULE","topic":"履约",
						"body":"【PDF 原件 1358339d-a9ba-4214-b318-b4aaf62cfab3】\\n【PDF 第 1 页】\\n物流信息\\n【PDF 第 2 页】\\n订单咨询，请核对订单编号","scope":"履约","source":"操作规则","validFrom":"","validUntil":"",
						"references":[]}}
						""")
			.at("/summary/id")
			.asString();
		String source = "/api/wiki/article/" + article;
		call(source + "/submit", "{\"version\":1,\"comment\":\"\"}");
		call(source + "/publish", "{\"version\":2,\"comment\":\"已确认\"}");
		String definition = """
				{"name":"订单助手","description":"","avatar":"","instructions":"仅建议创建订单","placeholder":"订单编号",
				"temperature":0.2,"providerId":"fe2e723c-7844-409d-93e9-bc89ce78b790","providerVersion":1,"model":"test",
				"starters":[],"references":[{"id":"%s","release":1}],"variables":[],
				"tools":[{"kind":"ACTION","name":"createOrder","description":"建议创建订单","refId":"%s","version":1}]}
				"""
			.formatted(article, actionId);
		String id = call(API + "/create", "{\"version\":0,\"note\":\"\",\"definition\":" + definition + "}")
			.at("/summary/id")
			.asString();
		String path = API + "/" + id;
		String trial = UUID.randomUUID().toString();
		String session = UUID.randomUUID().toString();
		String prompt = "test:{\"tool\":\"createOrder\",\"arguments\":{\"number\":\"ORDER-PRIVATE\"}}";
		String preview = request(trial, session, 0, prompt, definition);
		assertThat(call(path + "/run", preview).get("actionId").asString()).isEqualTo(actionId);
		http(this.context, path + "/handoff", identifier(trial), 404);
		http(this.context, path + "/feedback", feedback(trial, true), 409);
		assertThat(call(path + "/metrics", null).get("runs").asLong()).isZero();
		call(path + "/publish", "{\"version\":1}");
		String requestId = UUID.randomUUID().toString();
		String body = request(requestId, session, 1, prompt, null);
		var result = call(path + "/run", body);
		assertThat(result.get("actionId").asString()).isEqualTo(actionId);
		assertThat(result.at("/parameters/number").asString()).isEqualTo("ORDER-PRIVATE");
		http(this.context, path + "/run", body, 409);
		http(this.context, path + "/run", body.replace("ORDER-PRIVATE", "other"), 409);
		String second = UUID.randomUUID().toString();
		var answer = call(path + "/run", request(second, session, 1, "订单咨询", null));
		var detail = call(path + "/runs/" + second + "/trace", null);
		assertThat(detail.get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(detail.at("/spans/0/parentId").asInt()).isZero();
		assertThat(detail.get("spans").toString()).contains("WIKI", "\"page\":2", "MODEL")
			.doesNotContain("订单咨询", "ORDER-PRIVATE", "1358339d", "模拟回答");
		assertThat(answer.get("steps").toString()).contains("\"page\":2").doesNotContain("1358339d");
		assertThat(answer.get("answer").asString()).isEqualTo("模拟回答");
		http(this.context, path + "/handoff", identifier(second), 404);
		verifyMetrics(path, requestId);
		var chat = call(path + "/handoff", identifier(requestId));
		assertThat(chat.get("messages").size()).isZero();
		assertThat(call(path + "/handoff", identifier(requestId))).isEqualTo(chat);
		assertThat(call("/api/aip/chat/list", null).get("total").asLong()).isOne();
		var db = this.context.getBean(DSLContext.class);
		assertThat(db.fetchSingle("select count(*) from ont_object_instance where type_id=?", UUID.fromString(type))
			.get(0, Long.class)).isZero();
		assertThat(db.fetch("select to_jsonb(r)::text from ont_aip_agent_run r").getValues(0, String.class).toString())
			.doesNotContain("ORDER-PRIVATE", "订单咨询", "仅建议创建订单", "模拟回答");
		checkIsolation(actor, path, requestId);
		call("/api/aip/chat/" + chat.at("/summary/id").asString() + "/delete", "{\"version\":1}");
		http(this.context, path + "/handoff", identifier(requestId), 404);
		verifyFailure(path, session, prompt);
		String next = UUID.randomUUID().toString();
		call(path + "/run", request(next, session, 1, prompt, null));
		String chatId = call(path + "/handoff", identifier(next)).at("/summary/id").asString();
		verifyTransferredAction(path, chatId, actions, actionId, article);
		verifySessions(definition, source);
	}

	/**
	 * @param definition 带工具的工作定义
	 * @param source 已发布的知识依据
	 */
	private void verifySessions(String definition, String source) {
		String path = API + "/"
				+ call(API + "/create", "{\"version\":0,\"note\":\"\",\"definition\":" + definition + "}")
					.at("/summary/id")
					.asString();
		String session = UUID.randomUUID().toString();
		String group = path + "/sessions/" + session + "?release=";
		call(path + "/publish", "{\"version\":1}");
		String withTools = retained(session, 1, "工具范围不允许留存");
		http(this.context, path + "/run", withTools, 422);
		call(path + "/run", request(UUID.randomUUID().toString(), session, 1, "不要保留", null));
		assertThat(call(group + 1, null).at("/items/0/retained").asBoolean()).isFalse();
		var plain = (tools.jackson.databind.node.ObjectNode) JSON.readTree(definition);
		plain.putArray("tools");
		call(path + "/update", "{\"version\":1,\"note\":\"\",\"definition\":" + plain + "}");
		call(path + "/publish", "{\"version\":2}");
		call(path + "/run", retained(session, 2, "本人选择留存"));
		var sessions = call(path + "/sessions?release=2", null);
		assertThat(sessions.at("/items/0/retained").asLong()).isOne();
		assertThat(sessions.toString()).doesNotContain("本人选择留存", "模拟回答");
		var restored = call(group + 2, null);
		assertThat(restored.at("/items/0/answer").asString()).isEqualTo("模拟回答");
		assertThat(restored.at("/items/0/question").asString()).isEqualTo("本人选择留存");
		assertThat(restored.get("total").asLong()).isOne();
		assertThat(call(group + 1, null).toString()).doesNotContain("本人选择留存", "不要保留", "模拟回答");
		http(this.context, group + 0, null, 422);
		http(this.context, group + 3, null, 404);
		String forget = JSON.writeValueAsString(Map.of("sessionId", session, "release", 2));
		call(path + "/forget", forget);
		assertThat(call(group + 2, null).at("/items/0/retained").asBoolean()).isFalse();
		call(path + "/run", retained(session, 2, "来源废止时不得显示"));
		call(source + "/retire", "{\"version\":3,\"comment\":\"停用\"}");
		http(this.context, group + 2, null, 404);
		call(path + "/forget", forget);
		assertThat(call(path + "/sessions?release=2", null).at("/items/0/retained").asLong()).isZero();
	}

	/**
	 * @param session 本人会话
	 * @param release 指定发布版本
	 * @param question 本轮问题
	 * @return 显式留存的本轮请求
	 */
	private String retained(String session, long release, String question) {
		var input = (tools.jackson.databind.node.ObjectNode) JSON
			.readTree(request(UUID.randomUUID().toString(), session, release, question, null));
		input.put("keepHistory", true);
		return input.toString();
	}

	/**
	 * @param path 助手资源
	 * @param session 会话标识
	 * @param prompt 模拟工具建议
	 */
	private void verifyFailure(String path, String session, String prompt) {
		String failed = UUID.randomUUID().toString();
		http(this.context, path + "/run", request(failed, session, 1, prompt.replace("createOrder", "otherTool"), null),
				422);
		var row = call(path + "/runs", null).at("/items/0");
		assertThat(row.get("status").asString()).isEqualTo("FAILED");
		var failure = call(path + "/runs/" + failed + "/trace", null);
		assertThat(failure.get("status").asString()).isEqualTo("FAILED");
		assertThat(failure.at("/spans/0/errorCode").asString()).isNotBlank();
		assertThat(failure.toString()).doesNotContain("ORDER-PRIVATE", "otherTool");
		this.context.getBean(DSLContext.class)
			.execute("update ont_aip_agent_run set trace='[]'::jsonb where request_id=?", UUID.fromString(failed));
		assertThat(call(path + "/runs/" + failed + "/trace", null).get("spans").size()).isZero();
		assertThat(row.get("steps").toString()).contains("MODEL").doesNotContain("ORDER-PRIVATE");
		assertThat(call(path + "/metrics", null).get("failed").asLong()).isOne();
		// 模拟请求已领取而服务中断，失效行不能长期显示为运行中，也不能因重试重复调用模型。
		this.context.getBean(DSLContext.class).execute("""
				update ont_aip_agent_run set status='RUNNING',expires_at=now()-interval '1 second',
				    create_time=now()-interval '181 seconds' where request_id=?
				""", UUID.fromString(failed));
		assertThat(call(path + "/metrics", null).get("failed").asLong()).isOne();
		assertThat(call(path + "/runs", null).toString()).doesNotContain("RUNNING");
		http(this.context, path + "/run", request(failed, session, 1, prompt, null), 409);
	}

	/**
	 * @param path 助手资源
	 * @param chatId 转入的会话
	 * @param actions 动作测试入口
	 * @param actionId 建议动作
	 * @param article 固定知识依据
	 */
	private void verifyTransferredAction(String path, String chatId, ActionFixtures actions, String actionId,
			String article) {
		String endpoint = "/api/aip/chat/" + chatId + "/action/" + actionId;
		String reference = "{\"id\":\"" + article + "\",\"release\":1}";
		String proposal = """
				{"request":%s,"references":[%s]}
				""".formatted(actions.request("", 0, Map.of("number", "CHECK-1")), reference);
		http(this.context, endpoint + "/preview", proposal.replace(reference, ""), 409);
		http(this.context, endpoint.replace(actionId, UUID.randomUUID().toString()) + "/preview", proposal, 409);
		String token = call(endpoint + "/preview", proposal).get("token").asString();
		String confirm = """
				{"confirmed":true,"proposal":%s,"token":"%s"}
				""".formatted(proposal, token);
		http(this.context, endpoint + "/confirm", confirm.replace(reference, ""), 409);
		call(path + "/delete", "{\"version\":1}");
		http(this.context, endpoint + "/preview", proposal, 404);
		http(this.context, endpoint + "/confirm", confirm, 404);
	}

	/**
	 * @param path 本人助手
	 * @param requestId 已完成的请求
	 */
	private void verifyMetrics(String path, String requestId) {
		call(path + "/feedback", feedback(requestId, true));
		call(path + "/feedback", feedback(requestId, true));
		assertThat(call(path + "/metrics", null).get("positive").asLong()).isOne();
		call(path + "/feedback", feedback(requestId, false));
		var metrics = call(path + "/metrics", null);
		assertThat(metrics.get("sessions").asLong()).isOne();
		assertThat(metrics.get("users").asLong()).isOne();
		assertThat(metrics.get("positive").asLong()).isZero();
		assertThat(metrics.get("negative").asLong()).isOne();
		assertThat(metrics.get("runs").asLong()).isEqualTo(2);
		assertThat(metrics.at("/usage/0/release").asLong()).isOne();
		assertThat(metrics.at("/usage/0/runs").asLong()).isEqualTo(2);
		var runs = call(path + "/runs", null);
		assertThat(runs.get("total").asLong()).isEqualTo(3);
		assertThat(runs.toString()).contains("SUCCEEDED", "createOrder").doesNotContain("ORDER-PRIVATE", "模拟回答");
	}

	/**
	 * @param actor 所有人
	 * @param path 本人助手
	 * @param requestId 本人请求
	 */
	private void checkIsolation(AuthenticatedIdentity actor, String path, String requestId) {
		var other = new AuthenticatedIdentity(actor.issuer(), "agent-observer", "观察者");
		this.context.getBean(IdentityDirectoryService.class).syncVerifiedIdentity(other);
		var role = this.context.getBean(RoleManagementService.class)
			.createRole("agent_observer", "助手观察者", true, BusinessWriteFixtures.metadata());
		this.context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(),
					List.of("aip:agent:read", "aip:agent:execute", "system:llm-provider:execute"),
					BusinessWriteFixtures.metadata());
		this.context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(other.subject()), BusinessWriteFixtures.metadata());
		this.login.accept(other.subject());
		http(this.context, path + "/metrics", null, 404);
		http(this.context, path + "/runs", null, 404);
		http(this.context, path + "/runs/" + requestId + "/trace", null, 404);
		http(this.context, path + "/feedback", feedback(requestId, true), 409);
		http(this.context, path + "/handoff", identifier(requestId), 403);
		this.login.accept(actor.subject());
		assertThat(call(path + "/metrics", null).get("negative").asLong()).isOne();
	}

	/**
	 * @param id 请求标识
	 * @param session 会话标识
	 * @param release 正式版本
	 * @param question 问题或模拟工具回复
	 * @param definition 仅试聊需要的配置
	 * @return 已确认外发的请求
	 */
	private String request(String id, String session, long release, String question, String definition) {
		var body = JSON.createObjectNode();
		body.put("requestId", id);
		body.put("sessionId", session);
		body.put("release", release);
		body.put("question", question);
		body.putArray("history");
		body.putObject("variables");
		body.put("confirmed", true);
		body.put("nativeTools", false);
		if (definition != null)
			body.set("definition", JSON.readTree(definition));
		return body.toString();
	}

	/**
	 * @param id 请求标识
	 * @return 转入请求
	 */
	private String identifier(String id) {
		return JSON.writeValueAsString(Map.of("requestId", id));
	}

	/**
	 * @param id 请求标识
	 * @param helpful 本次评价
	 * @return 反馈请求
	 */
	private String feedback(String id, boolean helpful) {
		return JSON.writeValueAsString(Map.of("requestId", id, "helpful", helpful));
	}

	/**
	 * @param path 接口地址
	 * @param body 空值表示读取
	 * @return 业务数据
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(this.context, path, body, 200)).get("data");
	}

}
