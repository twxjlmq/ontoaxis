package io.ontoaxis.app;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 使用受控模型响应与真实 HTTP、数据库验证生成、编辑、测试、发布和套件调用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class EvalFunctionFixtures {

	static final String REPLY = """
			{"code":"StatusGrader","name":"状态评估","description":"比较发货状态",
			 "blocks":[{"name":"equal","operator":"EQ","arguments":[{"kind":"REF","value":"actual"},{"kind":"REF","value":"expected"}]}],
			 "tests":[{"name":"相同","inputs":{"actual":"a","expected":"a"},"expected":"true"},
			 {"name":"不同","inputs":{"actual":"a","expected":"b"},"expected":"false"}]}
			""";

	private static final String SUITES = "/api/aip/evals/suites";

	private static final String FUNCTIONS = "/api/logic/function";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	/**
	 * @param context 测试服务
	 */
	EvalFunctionFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/**
	 * 检查未确认外发、生成后无自动保存、失败测试阻断发布、过期版本及实际评分。
	 * @param path 已发布的发货函数地址
	 */
	void verify(String path) {
		String request = """
				{"model":{"providerId":"fe2e723c-7844-409d-93e9-bc89ce78b790","providerVersion":0,"model":"function-test"},
				 "instructions":"发货状态一致","outputType":"BOOLEAN","confirmed":true}
				""";
		String suggest = SUITES + "/suggest-function";
		http(this.context, suggest, request.replace("true", "false"), 422);
		var before = call(FUNCTIONS + "/list", null).get("total");
		var draft = call(suggest, request);
		assertThat(draft.at("/inputs/0/name").asString()).isEqualTo("actual");
		assertThat(draft.at("/inputs/1/name").asString()).isEqualTo("expected");
		assertThat(call(FUNCTIONS + "/list", null).get("total")).isEqualTo(before);
		String definition = "{\"definition\":" + draft + ",\"version\":%d}";
		String failed = definition.replace("\"expected\":\"false\"", "\"expected\":\"true\"");
		var created = call(FUNCTIONS + "/create", failed.formatted(0));
		String id = created.at("/summary/id").asString();
		String function = FUNCTIONS + "/" + id;
		assertThat(call(function + "/test", failed.formatted(1)).at("/assertions/1/passed").asBoolean()).isFalse();
		http(this.context, function + "/publish", "{\"version\":1}", 422);
		call(function + "/update", definition.formatted(1));
		assertThat(call(function + "/test", definition.formatted(2)).at("/assertions/1/passed").asBoolean()).isTrue();
		http(this.context, function + "/publish", "{\"version\":1}", 409);
		var published = call(function + "/publish", "{\"version\":2}");
		long release = published.at("/summary/release").asLong();
		assertThat(release).isPositive();
		verifyBinding(path.substring(path.lastIndexOf('/') + 1), id, release);
	}

	/** 评估器必须使用确认发布的版本，不能绑定未保存的模型返回。 */
	private void verifyBinding(String target, String id, long release) {
		String body = """
				{"version":0,"definition":{"name":"自定义判分","targets":[
				 {"name":"目标","kind":"LOGIC","resourceId":"%s","release":2,"bindings":{}}],
				 "cases":[{"name":"发货","values":{"answer":"已发货"}},{"name":"未发货","values":{"answer":"未发货"}}],
				 "metrics":[{"name":"状态","matchMode":"FUNCTION","block":"","expectedColumn":"answer",
				 "ignoreCase":false,"ignoreWhitespace":false,"grader":{"resourceId":"%s","version":%d,
				 "bindings":{"actual":"actual","expected":"expected"}}}]}}
				""".formatted(target, id, release);
		String suite = SUITES + "/" + call(SUITES + "/create", body).get("id").asString();
		var results = call(suite + "/run", """
				{"version":1,"confirmed":true,"graderConfirmed":false,"caseNumber":0,"iterations":1,"targets":[1]}
				""").get("results");
		assertThat(results.at("/0/status").asString()).isEqualTo("PASSED");
		assertThat(results.at("/1/status").asString()).isEqualTo("FAILED");
		call(suite + "/delete", "{\"version\":1}");
	}

	/** 使用当前测试身份调用 HTTP 入口。 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(this.context, path, body, 200)).get("data");
	}

}
