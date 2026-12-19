package io.ontoaxis.app;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import io.ontoaxis.aip.service.impl.EvalSuiteStorageService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 经 HTTP 和 PostgreSQL 验证多套件、多目标及隔离场景，测试函数不连接外部模型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class EvalSuiteFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String ROOT = "/api/aip/evals/suites";

	private static final String RUN = """
			{"version":1,"confirmed":true,"graderConfirmed":false,"caseNumber":0,"iterations":2,"targets":[1,2]}
			""";

	private static final String FIRST = "{\"version\":1}";

	private final AssertableApplicationContext context;

	/**
	 * @param context 测试应用
	 */
	EvalSuiteFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/**
	 * @param path 发货函数地址，第二版输出已发货，第三版输出已签收
	 */
	void verify(String path) {
		String id = path.substring(path.lastIndexOf('/') + 1);
		String body = """
				{"version":0,"definition":{"name":"shipmentA","targets":[
				 {"name":"发货","kind":"LOGIC","resourceId":"%s","release":2,"bindings":{}},
				 {"name":"签收","kind":"LOGIC","resourceId":"%s","release":3,"bindings":{}}],
				 "cases":[{"name":"状态","values":{"answer":"已发货","prefix":"已"}}],
				 "metrics":[
				 {"name":"前缀","matchMode":"CONTAINS","block":"","expectedColumn":"prefix",
				  "ignoreCase":false,"ignoreWhitespace":false},
				 {"name":"距离","matchMode":"LEVENSHTEIN","block":"status","expectedColumn":"answer",
				  "ignoreCase":false,"ignoreWhitespace":false,"threshold":0},
				 {"name":"不等于发货","matchMode":"EXACT","block":"","expectedColumn":"answer",
				  "ignoreCase":false,"ignoreWhitespace":false,"targets":[2],"goal":false}]}}
				""".formatted(id, id);
		http(this.context, ROOT + "/create", body.replace("距离", "前缀"), 422);
		http(this.context, ROOT + "/create", body.replace("[2]", "[3]"), 422);
		String first = create(body.replace("\"metrics\":", "\"columns\":[\"prefix\",\"answer\"],\"metrics\":"));
		assertThat(call(first, null).at("/definition/columns/0").asString()).isEqualTo("prefix");
		String other = create(body.replace("shipmentA", "shipmentB"));
		assertThat(first).isNotEqualTo(other);
		var list = call(ROOT + "/list?keyword=SHIPMENT&page=2&pageSize=1", null);
		assertThat(list.get("total").asInt()).isEqualTo(2);
		assertThat(list.at("/items/0/targetCount").asInt()).isEqualTo(2);
		assertThat(list.at("/items/0/metricCount").asInt()).isEqualTo(3);
		assertThat(list.toString()).doesNotContain("已发货");
		assertThat(call(first, null).at("/definition/name").asString()).isEqualTo("shipmentA");
		verifyMetrics(first, path);
		verifyAccess(first);
		assertThat(call(other + "/runs", null).get("total").asInt()).isZero();
		verifyRevision(first, body);
		call(other + "/delete", FIRST);
		assertThat(call(ROOT + "/list?keyword=SHIPMENT", null).get("total").asInt()).isZero();
		verifyScenario();
	}

	/** 判定复用一次目标执行。未命中的指标不应被其他通过指标覆盖。 */
	private void verifyMetrics(String suite, String path) {
		String run = suite + "/run";
		http(this.context, run, RUN.replace("true", "false"), 422);
		http(this.context, run, RUN.replace("[1,2]", "[3]"), 422);
		var result = call(run, RUN);
		var rows = result.get("results");
		assertThat(rows.size()).isEqualTo(4);
		var requests = new HashSet<String>();
		for (JsonNode row : rows) {
			assertThat(requests.add(row.get("requestId").asString())).isTrue();
			assertThat(row.at("/metrics/0/status").asString()).isEqualTo("PASSED");
			if (row.at("/target/release").asInt() == 2) {
				assertThat(row.get("metrics").size()).isEqualTo(2);
				assertThat(row.get("status").asString()).isEqualTo("PASSED");
				assertThat(row.at("/metrics/1/score").asDouble()).isZero();
			}
			else {
				assertThat(row.at("/target/release").asInt()).isEqualTo(3);
				assertThat(row.get("status").asString()).isEqualTo("FAILED");
				assertThat(row.at("/metrics/1/status").asString()).isEqualTo("FAILED");
				assertThat(row.at("/metrics/2/status").asString()).isEqualTo("PASSED");
			}
		}
		assertThat(rows.at("/0/requestId").asString()).isNotBlank();
		assertThat(call(path + "/runs/" + rows.at("/0/requestId").asString() + "/trace", null).get("spans").size())
			.isPositive();
		var one = call(run, RUN.replace("[1,2]", "[2]").replace("Number\":0", "Number\":1"));
		assertThat(one.get("results").size()).isEqualTo(2);
		assertThat(one.at("/results/0/target/release").asInt()).isEqualTo(3);
		var history = call(suite + "/runs?page=2&pageSize=1", null);
		assertThat(history.get("total").asInt()).isEqualTo(2);
		assertThat(history.at("/items/0/id")).isEqualTo(result.get("id"));
		assertThat(history.at("/items/0/results")).isEqualTo(rows);
		assertThat(history.toString()).doesNotContain("已发货", "已签收");
	}

	/** 不允许调用方用当前授权查询其他主体的目录、套件和历史。 */
	private void verifyAccess(String suite) {
		String id = suite.substring(ROOT.length() + 1);
		var owner = this.context.getBean(CurrentIdentityProvider.class).getCurrentIdentity();
		var other = new AuthenticatedIdentity(owner.issuer(), "other", "other");
		var storage = this.context.getBean(EvalSuiteStorageService.class);
		assertThatThrownBy(() -> storage.list(other, "", 1, 10)).isInstanceOfSatisfying(BusinessException.class,
				error -> assertThat(error.status()).isEqualTo(403));
		assertThatThrownBy(() -> storage.loadEvaluationSuite(other, id)).isInstanceOfSatisfying(BusinessException.class,
				error -> assertThat(error.status()).isEqualTo(403));
		assertThatThrownBy(() -> storage.history(other, id, 1, 10, "")).isInstanceOfSatisfying(BusinessException.class,
				error -> assertThat(error.status()).isEqualTo(403));
	}

	/** 另一编辑器提交后，旧版本不能覆盖、发起执行或删除。 */
	private void verifyRevision(String suite, String body) {
		String update = body.replace("version\":0", "version\":1").replace("shipmentA", "shipmentC");
		assertThat(call(suite + "/update", update).get("version").asInt()).isEqualTo(2);
		http(this.context, suite + "/update", update, 409);
		http(this.context, suite + "/run", RUN, 409);
		http(this.context, suite + "/delete", FIRST, 409);
		assertThat(call(suite + "/runs", null).at("/items/0/version").asInt()).isOne();
		call(suite + "/delete", "{\"version\":2}");
		http(this.context, suite, null, 404);
		http(this.context, suite + "/runs", null, 404);
	}

	/** 将合成对象属性绑定至回显函数，验证失败和成功迭代之间的对象隔离。 */
	private void verifyScenario() {
		String logic = "/api/aip/logic/" + call("/api/aip/logic/create", """
				{"definition":{"name":"模拟操作","description":"","inputs":["edits"],"blocks":[
				 {"kind":"VARIABLE","name":"unit","prompt":"test","resourceId":"","version":0,"model":"","bindings":{}}
				],"output":"edits","outputType":"JSON"},"note":"仅回显输入"}
				""").at("/summary/id").asString();
		call(logic + "/publish", FIRST);
		String id = logic.substring(logic.lastIndexOf('/') + 1);
		String command = JSON.writeValueAsString(
				List.of(Map.of("operation", "EDIT", "object", "Order/1", "properties", Map.of("status", "模拟签收"))));
		String body = """
				{"version":0,"definition":{"name":"隔离","targets":[
				 {"name":"回显","kind":"LOGIC","resourceId":"%s","release":1,"bindings":{"edits":"command"}}],
				 "cases":[{"name":"非法操作","values":{"command":"{}"},"scenario":{
				 "setup":[],"inputs":{},
				 "expected":[{"operation":"CREATE","object":"Order/1","properties":{"status":"模拟签收"}}]}},
				 {"name":"状态","values":{},"scenario":{
				 "setup":[{"operation":"CREATE","object":"Order/1","properties":{"status":"待发货","plan":%s}}],
				 "inputs":{"command":"Order/1.plan"},
				 "expected":[{"operation":"EDIT","object":"Order/1","properties":{"status":"模拟签收"}}]}}],
				 "metrics":[]}}
				""".formatted(id, JSON.writeValueAsString(command));
		http(this.context, ROOT + "/create", body.replace("Order/1.plan", "Order/1.missing"), 422);
		String suite = create(body);
		String run = RUN.replace("[1,2]", "[1]");
		var results = call(suite + "/run", run).get("results");
		assertThat(results.size()).isEqualTo(4);
		assertThat(results.at("/0/caseNumber").asInt()).isOne();
		assertThat(results.at("/3/caseNumber").asInt()).isEqualTo(2);
		for (JsonNode row : results) {
			if (row.get("caseNumber").asInt() == 1) {
				assertThat(row.get("status").asString()).isEqualTo("ERROR");
				assertThat(row.at("/metrics/0/errorCode").asString()).isEqualTo("EVAL_SCENARIO_OUTPUT");
				continue;
			}
			assertThat(row.get("status").asString()).isEqualTo("PASSED");
			assertThat(row.at("/metrics/0/name").asString()).isEqualTo("隔离场景");
			assertThat(row.at("/changes/0/operation").asString()).isEqualTo("EDIT");
			assertThat(row.at("/changes/0/properties/0").asString()).isEqualTo("status");
		}
		assertThat(call(suite + "/runs", null).toString()).doesNotContain("模拟签收", "待发货");
		call(suite + "/delete", FIRST);
		call(logic + "/delete", FIRST);
	}

	/**
	 * @return 创建成功的套件路径。
	 */
	private String create(String body) {
		var suite = call(ROOT + "/create", body);
		assertThat(suite.get("version").asInt()).isOne();
		return ROOT + "/" + suite.get("id").asString();
	}

	/**
	 * @return 成功响应中的业务数据。
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(this.context, path, body, 200)).get("data");
	}

}
