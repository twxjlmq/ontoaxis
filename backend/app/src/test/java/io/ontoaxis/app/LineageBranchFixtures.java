package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.workshop.service.impl.LineageBranchService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 用真实函数、应用和自动化工作稿验证分支合并、冲突回滚及权限边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class LineageBranchFixtures {

	private static final String BRANCH = "/api/lineage/branches";

	private static final String LOGIC = "/api/logic/function";

	private static final String APP = "/api/workshop/app";

	private static final String RULE = "/api/automation/rule";

	private static final JsonMapper JSON = new JsonMapper();

	private static final String DEFINITION = """
			{"code":"BranchTitle","name":"标题","description":"",
			"inputs":[{"name":"key","type":"STRING","description":""}],
			"blocks":[{"name":"formatted","operator":"UPPER","arguments":[{"kind":"REF","value":"key"}]}],
			"outputType":"STRING","tests":[]}
			""";

	private final AssertableApplicationContext context;

	/**
	 * @param context 隔离数据库上下文
	 */
	LineageBranchFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/**
	 * @param actor 已授权管理员
	 */
	void verify(AuthenticatedIdentity actor) {
		String function = create(LOGIC, DEFINITION);
		String logic = LOGIC + "/" + function;
		publish(logic, 1);
		String body = """
				{"name":"变更应用","description":"","variables":[],
				"pages":[{"id":"page","name":"首页","sections":[{"id":"area","name":"待办","columns":2,"widgets":[
				{"id":"title","name":"标题","kind":"FUNCTION","source":"","fields":[],"text":"",
				"refId":"%s","version":1,"bindings":{"key":"sample"}}]}]}]}
				""".formatted(function);
		String app = create(APP, body);
		String workshop = APP + "/" + app;
		publish(workshop, 1);
		String rule = create(RULE, """
				{"name":"分支计划","description":"","triggerType":"TIME","sourceId":"",
				"eventKind":"TIME","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				"functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,"actionId":"","actionVersion":0,
				"parameters":{},"notification":"","cooldownSeconds":3600,
				"schedule":{"frequency":"INTERVAL","minutes":1,"time":"09:00","weekday":1,"zone":"Asia/Shanghai",
				"missed":"LATEST","thresholdOperator":"GTE","threshold":1},"steps":[
				{"key":"normalize","name":"标准化","kind":"FUNCTION","refId":"%s","version":1,
				"bindings":{"key":"test"},"requireTrue":false,"text":"","reviewers":[],"condition":"","expected":""}]}
				""".formatted(function));
		String automation = RULE + "/" + rule;
		publish(automation, 1);
		call(logic + "/update", draft(2, DEFINITION.replace("标题", "标题二")));
		publish(logic, 3);
		String candidate = BRANCH + "/candidates?kind=WORKSHOP&resourceId=" + app;
		assertThat(call(candidate, null).at("/0/compatible").asBoolean()).isTrue();
		assertThat(call(BRANCH + "/candidates?kind=AUTOMATION&resourceId=" + rule, null).at("/0/toVersion").asLong())
			.isEqualTo(2);
		String changes = changes(function, app, rule, 2, 2);
		String id = call(BRANCH + "/save", save("", 0, changes)).get("id").asString();
		String path = BRANCH + "/" + id + "/transition";
		http(context, path, transition(1, "MERGE"), 409);
		call(path, transition(1, "PROPOSE"));
		http(context, BRANCH + "/save", save(id, 2, changes), 409);
		verifyAccess(actor, id);
		// 自动化先写，后一个应用发生并发修改，事务必须回滚前一份工作稿。
		call(workshop + "/update", draft(2, body.replace("变更应用", "并发修改")));
		http(context, path, transition(2, "MERGE"), 409);
		assertThat(call(automation + "/detail", null).at("/definition/steps/0/version").asLong()).isOne();
		assertThat(call(BRANCH, null).at("/0/status").asString()).isEqualTo("PROPOSED");
		call(path, transition(2, "WITHDRAW"));
		String duplicate = call(BRANCH + "/save", save("", 0, changes(function, app, rule, 3, 2))).get("id").asString();
		assertThat(call(BRANCH + "/" + duplicate + "/transition", transition(1, "DISCARD")).get("status").asString())
			.isEqualTo("DISCARDED");
		call(BRANCH + "/save", save(id, 3, changes(function, app, rule, 3, 2)));
		http(context, path, transition(3, "PROPOSE"), 409);
		call(path, transition(4, "PROPOSE"));
		assertThat(call(path, transition(5, "MERGE")).get("status").asString()).isEqualTo("MERGED");
		http(context, path, transition(6, "MERGE"), 409);
		String version = "/definition/pages/0/sections/0/widgets/0/version";
		assertThat(call(workshop + "/detail", null).at(version).asLong()).isEqualTo(2);
		assertThat(call(workshop + "/run", null).at(version).asLong()).isOne();
		assertThat(call(automation + "/detail", null).at("/definition/steps/0/version").asLong()).isEqualTo(2);
		assertThat(call(automation + "/detail?release=1", null).at("/definition/steps/0/version").asLong()).isOne();
		call(logic + "/update", draft(4, DEFINITION.replace("key", "other")));
		publish(logic, 5);
		assertThat(call(candidate, null).at("/0/compatible").asBoolean()).isFalse();
		String incompatible = changes(function, app, rule, 4, 3).replace("\"fromVersion\":1", "\"fromVersion\":2");
		assertThat(http(context, BRANCH + "/save", save("", 0, incompatible), 409)).contains("输入名称");
	}

	private void verifyAccess(AuthenticatedIdentity actor, String id) {
		var service = context.getBean(LineageBranchService.class);
		var permissions = Set.of("lineage:graph:read", "logic:function:read", "workshop:app:read",
				"automation:rule:read", "automation:rule:update");
		var limited = new EffectiveAuthorizationDTO(actor, Set.of(), permissions, Map.of(), Map.of());
		assertThatThrownBy(() -> service.transition(limited, id, 2, "MERGE"))
			.isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.status()).isEqualTo(403));
		var other = new EffectiveAuthorizationDTO(new AuthenticatedIdentity(actor.issuer(), "selected", "selected"),
				Set.of(), permissions, Map.of(), Map.of());
		assertThat(service.list(other, 1)).isEmpty();
		assertThatThrownBy(() -> service.transition(other, id, 2, "WITHDRAW"))
			.isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.status()).isEqualTo(404));
	}

	private String changes(String function, String app, String rule, int base, int target) {
		return """
				[{"kind":"WORKSHOP","resourceId":"%s","baseVersion":%d,"functionId":"%s","fromVersion":1,"toVersion":%d},
				{"kind":"AUTOMATION","resourceId":"%s","baseVersion":%d,"functionId":"%s","fromVersion":1,"toVersion":%d}]
				"""
			.formatted(app, base, function, target, rule, target, function, target);
	}

	private String save(String id, int version, String changes) {
		return JSON.writeValueAsString(
				Map.of("id", id, "version", version, "name", "升级标题", "changes", JSON.readTree(changes)));
	}

	private String transition(int version, String operation) {
		return JSON.writeValueAsString(Map.of("version", version, "operation", operation));
	}

	private String create(String path, String definition) {
		return call(path + "/create", draft(0, definition)).at("/summary/id").asString();
	}

	private String draft(int version, String definition) {
		return JSON.writeValueAsString(Map.of("version", version, "definition", JSON.readTree(definition)));
	}

	private void publish(String path, int version) {
		call(path + "/publish", JSON.writeValueAsString(Map.of("version", version)));
	}

	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

}
