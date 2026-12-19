package io.ontoaxis.app;

import java.util.Set;

import io.ontoaxis.aip.service.impl.AipLineageProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 已发布函数的评估、冲突与逐次轨迹。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AiLogicEvalFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	/**
	 * @param context 测试应用
	 */
	AiLogicEvalFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/**
	 * @param path 已发布第二版和第三版的函数地址
	 */
	void verify(String path) {
		String base = path + "/evals";
		assertThat(call("/api/aip/logic/list?publishedOnly=true", null).at("/items/0/version").asLong()).isEqualTo(3);
		assertThat(call(path + "/versions?publishedOnly=true", null).get("total").asInt()).isEqualTo(2);
		assertThat(call(base, null).get("version").asLong()).isZero();
		String suite = """
				{"name":"检查发货","version":0,"release":2,"cases":[
				{"name":"步骤","inputs":{},"block":"status","matchMode":"EXACT","expected":"已发货"},
				{"name":"最终","inputs":{},"expected":"未发货","matchMode":"LEVENSHTEIN","threshold":0}]}
				""";
		http(context, base, suite.replace("status", "unknown"), 422);
		http(context, base, suite.replace("{}", "{\"extra\":\"x\"}"), 422);
		assertThat(call(base, suite).get("version").asLong()).isOne();
		http(context, base, suite, 409);
		String run = """
				{"version":1,"release":2,"confirmed":true,"pricePerCall":0,"caseNumber":0,"iterations":2}
				""";
		http(context, base + "/run", run.replace("true", "false"), 422);
		var results = call(base + "/run", run).at("/runs/0/results");
		assertThat(results.size()).isEqualTo(4);
		assertThat(results.at("/0/status").asString()).isEqualTo("PASSED");
		assertThat(results.at("/3/status").asString()).isEqualTo("FAILED");
		assertThat(results.at("/3/score").asDouble()).isEqualTo(1d);
		assertThat(results.toString()).doesNotContain("已发货", "未发货");
		String request = results.at("/0/requestId").asString();
		assertThat(results.at("/1/requestId").asString()).isNotEqualTo(request);
		assertThat(call(path + "/runs/" + request + "/trace", null).get("spans").toString()).contains("status")
			.doesNotContain("已发货");
		var single = call(base + "/run", run.replace("Number\":0", "Number\":2")).at("/runs/0/results");
		assertThat(single.size()).isEqualTo(2);
		verifyLineage();
		verifyFailure();
		verifyExperiment();
		String judged = """
				{"version":1,"release":2,"name":"模型裁判","cases":[{"name":"标准","inputs":{},"expected":"","matchMode":"JUDGE","grader":{"resourceId":"fe2e723c-7844-409d-93e9-bc89ce78b790","version":0,"model":"judge-test","rubric":"包含发货信息"}}]}
				""";
		call(base, judged);
		String evaluate = run.replace("version\":1", "version\":2");
		http(context, base + "/run", evaluate, 422);
		var rated = call(base + "/run", evaluate.replace("true", "true,\"graderConfirmed\":true"))
			.at("/runs/0/results/0");
		assertThat(rated.get("status").asString()).isEqualTo("PASSED");
		assertThat(rated.get("modelCalls").asInt()).isOne();
		assertThat(rated.at("/graderSpan/kind").asString()).isEqualTo("JUDGE");
		var page = call(base + "/runs?page=2&pageSize=1", null);
		assertThat(page.get("total").asInt()).isEqualTo(3);
		String runId = page.at("/items/0/id").asString();
		assertThat(call(base + "/runs?runId=" + runId, null).at("/items/0/id").asString()).isEqualTo(runId);
		String analysis = """
				{"runId":"%s","providerId":"fe2e723c-7844-409d-93e9-bc89ce78b790","providerVersion":0,"model":"test","confirmed":true}
				"""
			.formatted(runId);
		http(context, base + "/analyze", analysis.replace("true", "false"), 422);
		assertThat(call(base + "/analyze", analysis).asString()).isEqualTo("模拟回答");
		String malformed = judged.replace("version\":1", "version\":2")
			.replace("judge-test", "invalid-test")
			.replace("}}]}", "}},{\"name\":\"继续\",\"inputs\":{},\"expected\":\"已发货\"}]}");
		call(base, malformed);
		var continued = call(base + "/run",
				run.replace("version\":1", "version\":3").replace("true", "true,\"graderConfirmed\":true"))
			.at("/runs/0/results");
		assertThat(continued.at("/0/graderSpan/status").asString()).isEqualTo("FAILED");
		assertThat(continued.at("/0/errorCode").asString()).isEqualTo("EVAL_GRADER_OUTPUT");
		assertThat(continued.at("/2/status").asString()).isEqualTo("PASSED");
		assertThat(single.at("/0/caseNumber").asInt()).isEqualTo(2);
		new EvalSuiteFixtures(context).verify(path);
		new EvalFunctionFixtures(context).verify(path);
	}

	/** 首条结果类型不符时保留失败段，第二条仍运行。 */
	private void verifyFailure() {
		String create = """
				{"definition":{"name":"金额","description":"","inputs":["value"],"blocks":[
				  {"kind":"VARIABLE","name":"unit","prompt":"CNY","resourceId":"","version":0,"model":"","bindings":{}}
				],"output":"value","outputType":"NUMBER"},"note":"输入检查"}
				""";
		String path = "/api/aip/logic/" + call("/api/aip/logic/create", create).at("/summary/id").asString();
		call(path + "/publish", "{\"version\":1}");
		call(path + "/evals", """
				{"name":"输出","version":0,"release":1,"cases":[
				{"name":"异常输入","inputs":{"value":"abc"},"expected":"1"},
				{"name":"正确输入","inputs":{"value":"1"},"expected":"1"}]}
				""");
		var results = call(path + "/evals/run", """
				{"version":1,"release":1,"confirmed":true,"pricePerCall":0}
				""").at("/runs/0/results");
		assertThat(results.at("/0/status").asString()).isEqualTo("ERROR");
		assertThat(results.at("/1/status").asString()).isEqualTo("PASSED");
		var trace = call(path + "/runs/" + results.at("/0/requestId").asString() + "/trace", null);
		assertThat(trace.get("status").asString()).isEqualTo("FAILED");
		verifyFunctionGrader(path);
		call(path + "/delete", "{\"version\":1}");
	}

	/** 显示最新发布版的依赖，但评估目标仍然是当时运行的版本。单例不覆盖完整运行。 */
	private void verifyLineage() {
		var actor = context.getBean(CurrentIdentityProvider.class).getCurrentIdentity();
		var provider = context.getBean(AipLineageProvider.class);
		var permissions = Set.of("aip:logic:read");
		var graph = provider.nodes(actor, permissions, 100);
		var suite = graph.stream().filter(node -> "AI_LOGIC_EVAL".equals(node.kind())).findFirst().orElseThrow();
		assertThat(suite.evaluation().release()).isEqualTo(2);
		assertThat(suite.evaluation().passed()).isOne();
		assertThat(suite.evaluation().total()).isEqualTo(2);
		assertThat(suite.evaluation().runId()).isNotBlank();
		assertThat(suite.inputs().getFirst().version()).isEqualTo(2);
		assertThat(graph.toString()).doesNotContain("已发货", "未发货");
		assertThat(provider.nodes(actor, permissions, 1)).hasSize(1);
		assertThat(provider.nodes(actor, Set.of(), 100)).isEmpty();
		assertThat(provider.nodes(new AuthenticatedIdentity(actor.issuer(), "other", "other"), permissions, 100))
			.isEmpty();
	}

	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

	/** 不修改原定义，每组单独保存，拒绝重复组合和超限。 */
	private void verifyExperiment() {
		var path = "/api/aip/logic/" + call("/api/aip/logic/create",
				"""
						{"definition":{"name":"分类","description":"","inputs":["q"],"blocks":[
						{"kind":"LLM","name":"classification","resourceId":"fe2e723c-7844-409d-93e9-bc89ce78b790","version":0,
						 "model":"test","bindings":{"q":"q"},"prompt":"原指令"}],"output":"classification","outputType":"STRING"},"note":""}
						""")
			.at("/summary/id")
			.asString();
		call(path + "/publish", "{\"version\":1}");
		call(path + "/evals", """
				{"name":"检查","version":0,"release":1,"cases":[{"name":"样例","inputs":{"q":"何时发货"},"expected":"模拟回答"}]}
				""");
		var experiment = """
				{"name":"实验一","block":"classification","release":1,"version":1,"iterations":1,"pricePerCall":0,
				 "models":[{"providerId":"fe2e723c-7844-409d-93e9-bc89ce78b790","providerVersion":0,"model":"test"}],
				 "prompts":["分类一","分类二"],"confirmed":true}
				""";
		String run = path + "/evals/experiments";
		http(context, run, experiment.replace("分类二", "分类一"), 422);
		http(context, run, experiment.replace("true", "false"), 422);
		http(context, run, experiment.replace("classification", "missing"), 422);
		var results = call(run, experiment).get("runs");
		assertThat(results.size()).isEqualTo(2);
		assertThat(results.at("/0/experimentId").asString()).isNotBlank()
			.isEqualTo(results.at("/1/experimentId").asString());
		assertThat(results.at("/0/parameters/0/block").asString()).isEqualTo("classification");
		assertThat(results.at("/0/parameters/0/model").asString()).isEqualTo("test");
		assertThat(results.at("/0/parameters/0/promptNumber").asInt())
			.isNotEqualTo(results.at("/1/parameters/0/promptNumber").asInt());
		assertThat(results.at("/0/variant").asString()).isNotEqualTo(results.at("/1/variant").asString());
		assertThat(results.at("/0/results/0/status").asString()).isEqualTo("PASSED");
		assertThat(results.toString()).doesNotContain("分类一", "分类二", "何时发货");
		assertThat(call(path + "/detail", null).at("/definition/blocks/0/prompt").asString()).isEqualTo("原指令");
		call(path + "/delete", "{\"version\":1}");
	}

	/** 普通函数作为评分器，验证除零错误隔离和数值阈值。 */
	private void verifyFunctionGrader(String path) {
		String function = "/api/logic/function/" + call("/api/logic/function/create",
				"""
						{"version":0,"definition":{"code":"EvalScore","name":"分值","description":"评估","inputs":[{"name":"parts","type":"NUMBER","description":"份数"}],
						"blocks":[{"name":"price","operator":"DIVIDE","arguments":[{"kind":"NUMBER","value":"20"},{"kind":"REF","value":"parts"}]}],
						"outputType":"NUMBER","tests":[{"name":"两份","inputs":{"parts":"2"},"expected":"10"}]}}
						""")
			.at("/summary/id")
			.asString();
		var publish = call(function + "/publish", "{\"version\":1}");
		String grade = """
				{"resourceId":"%s","version":1,"bindings":{"parts":"actual"},"direction":"MAX"}
				""".formatted(publish.at("/summary/id").asString());
		String suite = """
				 {"name":"评分","version":1,"release":1,"cases":[
				 {"name":"除零","inputs":{"value":"0"},"expected":"","matchMode":"FUNCTION","threshold":10,"grader":%s},
				 {"name":"正常","inputs":{"value":"2"},"expected":"","matchMode":"FUNCTION","threshold":10,"grader":%s}]}
				""".formatted(grade, grade);
		call(path + "/evals", suite);
		var results = call(path + "/evals/run", """
				{"version":2,"release":1,"confirmed":true,"pricePerCall":0}
				""").at("/runs/0/results");
		assertThat(results.at("/0/status").asString()).isEqualTo("ERROR");
		assertThat(results.at("/1/status").asString()).isEqualTo("PASSED");
		assertThat(results.at("/1/score").asDouble()).isEqualTo(10d);
	}

}
