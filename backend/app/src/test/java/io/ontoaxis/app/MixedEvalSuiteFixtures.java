package io.ontoaxis.app;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 使用已启用的助手函数和确定性 AI 函数验证跨目标列映射、裁判授权和逐项计分。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class MixedEvalSuiteFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String ROOT = "/api/aip/evals/suites";

	private static final String RUN = """
			{"version":1,"confirmed":true,"graderConfirmed":false,"caseNumber":0,"iterations":1,"targets":[1,2]}
			""";

	private static final String FIRST = "{\"version\":1}";

	private final AssertableApplicationContext context;

	/**
	 * @param context 使用本地模型替身的测试环境
	 */
	MixedEvalSuiteFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/**
	 * @param agent 已启用第二版只读函数的助手路径
	 */
	void verify(String agent) {
		String logic = "/api/aip/logic/" + call("/api/aip/logic/create", """
				{"definition":{"name":"问题回显","description":"","inputs":["query"],"blocks":[
				 {"kind":"VARIABLE","name":"tag","prompt":"test","resourceId":"","version":0,"model":"","bindings":{}}
				],"output":"query","outputType":"STRING"},"note":"验证跨目标参数映射"}
				""").at("/summary/id").asString();
		call(logic + "/publish", FIRST);
		String body = """
				{"version":0,"definition":{"name":"订单对照","targets":[
				 {"name":"助手","kind":"AGENT","resourceId":"%s","release":2,"bindings":{"question":"issue"}},
				 {"name":"回显","kind":"LOGIC","resourceId":"%s","release":1,"bindings":{"query":"issue"}}],
				 "cases":[{"name":"示例","values":{"issue":"请核对我的订单","answer":"模拟回答"}}],
				 "metrics":[
				 {"name":"裁判","matchMode":"JUDGE","block":"","expectedColumn":"answer","targets":[1],
				  "ignoreCase":false,"ignoreWhitespace":false,"grader":{"model":"judge-test","version":0,
				  "resourceId":"fe2e723c-7844-409d-93e9-bc89ce78b790","rubric":"按参考答案判断"}},
				 {"name":"参考答案","matchMode":"EXACT","block":"","expectedColumn":"answer",
				  "ignoreCase":false,"ignoreWhitespace":false},
				 {"name":"输入保持","matchMode":"EXACT","block":"","expectedColumn":"issue","targets":[2],
				  "ignoreCase":false,"ignoreWhitespace":false}]}}
				""".formatted(agent.substring(agent.lastIndexOf('/') + 1), logic.substring(logic.lastIndexOf('/') + 1));
		http(this.context, ROOT + "/create", body.replace("question", "hidden"), 422);
		String suite = ROOT + "/" + call(ROOT + "/create", body).get("id").asString();
		http(this.context, suite + "/run", RUN, 422);
		assertThat(call(suite + "/runs", null).get("total").asInt()).isZero();

		// 单独选择不使用模型裁判的目标，不要求额外外发确认。
		var selected = call(suite + "/run", RUN.replace("[1,2]", "[2]")).get("results");
		assertThat(selected.size()).isOne();
		assertThat(selected.at("/0/status").asString()).isEqualTo("FAILED");
		assertThat(selected.at("/0/metrics/0/status").asString()).isEqualTo("FAILED");
		assertThat(selected.at("/0/metrics/1/status").asString()).isEqualTo("PASSED");
		assertThat(selected.at("/0/modelCalls").asInt()).isZero();

		String confirmed = RUN.replace("false", "true");
		var rows = call(suite + "/run", confirmed).get("results");
		assertThat(rows.size()).isEqualTo(2);
		assertThat(rows.at("/0/target/kind").asString()).isEqualTo("AGENT");
		assertThat(rows.at("/0/status").asString()).isEqualTo("PASSED");
		assertThat(rows.at("/0/modelCalls").asInt()).isEqualTo(2);
		assertThat(rows.at("/0/metrics/0/graderSpan/kind").asString()).isEqualTo("JUDGE");
		assertThat(rows.at("/0/metrics/0/score").asDouble()).isEqualTo(1d);
		assertThat(rows.at("/1/target/kind").asString()).isEqualTo("LOGIC");
		assertThat(rows.at("/1/metrics")).isEqualTo(selected.at("/0/metrics"));
		assertThat(rows.at("/0/requestId")).isNotEqualTo(rows.at("/1/requestId"));
		var trace = call(agent + "/runs/" + rows.at("/0/requestId").asString() + "/trace", null);
		assertThat(trace.at("/spans/0/kind").asString()).isEqualTo("AGENT");

		// 无效裁判输出不能通过布尔取反变成成功，后续指标与另一个目标仍独立执行。
		String invalid = body.replaceFirst("version\":0", "version\":1")
			.replace("judge-test", "invalid-test")
			.replace("\"targets\":[1]", "\"targets\":[1],\"goal\":false");
		call(suite + "/update", invalid);
		var errors = call(suite + "/run", confirmed.replace("version\":1", "version\":2")).get("results");
		assertThat(errors.at("/0/status").asString()).isEqualTo("ERROR");
		assertThat(errors.at("/0/metrics/0/errorCode").asString()).isEqualTo("EVAL_GRADER_OUTPUT");
		assertThat(errors.at("/0/metrics/0/graderSpan/status").asString()).isEqualTo("FAILED");
		assertThat(errors.at("/0/metrics/1/status").asString()).isEqualTo("PASSED");
		assertThat(errors.at("/1/status").asString()).isEqualTo("FAILED");
		var history = call(suite + "/runs", null);
		assertThat(history.get("total").asInt()).isEqualTo(3);
		assertThat(history.toString()).doesNotContain("请核对我的订单", "模拟回答", "按参考答案判断");
		call(suite + "/delete", "{\"version\":2}");
		call(logic + "/delete", FIRST);
	}

	/**
	 * @return 成功响应中的业务数据。
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(this.context, path, body, 200)).get("data");
	}

}
