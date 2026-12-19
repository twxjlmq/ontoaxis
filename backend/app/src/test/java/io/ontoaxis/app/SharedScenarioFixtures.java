package io.ontoaxis.app;

import java.util.List;
import java.util.Set;

import io.ontoaxis.aip.service.impl.AipLineageProvider;
import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.service.ObjectSetReader;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证准备函数的模拟订单可被后续目标按集合查询，重复执行不污染正式对象或下一次场景。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class SharedScenarioFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String LOGIC = "/api/aip/logic";

	private static final String FUNCTION = "/api/logic/function";

	private static final String AGENT = "/api/aip/agent";

	private static final String SUITES = "/api/aip/evals/suites";

	private static final String RUN = """
			{"release":1,"inputs":{},"confirmed":true}
			""";

	private final AssertableApplicationContext context;

	/**
	 * @param context 隔离测试库的业务上下文
	 */
	SharedScenarioFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/**
	 * @param actor 执行人
	 * @param orders 订单类型
	 * @param path 已发布的创建、修改并读取订单的准备函数地址
	 */
	void verify(AuthenticatedIdentity actor, String orders, String path) {
		String set = call("/api/object/set/create", """
				{"typeId":"%s","name":"指定客户订单","kind":"DYNAMIC","description":"","version":0,
				 "query":{"search":"","filters":[{"property":"client","operator":"EQ","value":"shared-client"}],
				 "sort":"","descending":false,"page":1,"pageSize":20},"ids":[]}
				""".formatted(orders)).at("/summary/id").asString();
		String target = publishCount(orders, set);
		String run = LOGIC + "/" + target + "/run";
		var reader = this.context.getBean(ObjectSetReader.class);
		assertThat(reader.count(actor, orders, List.of())).isZero();
		assertThat(call(run, RUN).get("value").asString()).isEqualTo("0");
		String agent = publishAgent(orders, set);
		String preparation = path.substring(LOGIC.length() + 1);
		String suite = verifySuite(preparation, target, agent);
		verifyLineage(actor, preparation, target, agent, suite, set);
		assertThat(reader.count(actor, orders, List.of())).isZero();
		assertThat(call(run, RUN).get("value").asString()).isEqualTo("0");
	}

	/**
	 * @param orders 订单类型
	 * @param set 按准备函数第二步编辑的客户属性筛选的动态集合
	 * @return 执行确定性集合计数的 AIP Logic 标识
	 */
	private String publishCount(String orders, String set) {
		String function = call(FUNCTION + "/create", """
				{"version":0,"definition":{"code":"SharedOrderCount","name":"订单数量","description":"",
				 "inputs":[{"name":"orders","type":"OBJECT_SET","typeId":"%s","description":""}],
				 "blocks":[{"name":"current","operator":"SET_COUNT","arguments":[{"kind":"REF","value":"orders"}]}],
				 "outputType":"NUMBER","tests":[]}}
				""".formatted(orders)).at("/summary/id").asString();
		call(FUNCTION + "/" + function + "/publish", "{\"version\":1}");
		String target = call(LOGIC + "/create", """
				{"version":0,"definition":{"name":"读取场景订单","description":"","inputs":[],"blocks":[
				 {"name":"count","kind":"FUNCTION","resourceId":"%s","version":1,"prompt":"","model":"",
				  "bindings":{},"sets":{"orders":{"id":"%s","version":1}}}],"output":"count","outputType":"NUMBER"},
				 "note":""}
				""".formatted(function, set)).at("/summary/id").asString();
		call(LOGIC + "/" + target + "/publish", "{\"version\":1}");
		return target;
	}

	/**
	 * @param orders 订单类型
	 * @param set 与计数函数绑定同一版本的集合
	 * @return 启用了只读函数的助手标识
	 */
	private String publishAgent(String orders, String set) {
		String agent = call(AGENT + "/create", """
				{"version":0,"note":"","definition":{"name":"订单助手","description":"","avatar":"",
				 "instructions":"查阅订单","placeholder":"提问","temperature":0,
				 "providerId":"fe2e723c-7844-409d-93e9-bc89ce78b790","providerVersion":0,"model":"test",
				 "starters":[],"references":[],"tools":[],"variables":[
				  {"name":"订单","description":"","kind":"OBJECT_SET","value":"","visible":true,
				   "objectTypeId":"%s","setId":"%s","setVersion":1}]}}
				""".formatted(orders, set)).at("/summary/id").asString();
		call(AGENT + "/" + agent + "/publish", "{\"version\":1}");
		call(AGENT + "/" + agent + "/function/configure", "{\"release\":1,\"enabled\":true}");
		return agent;
	}

	/**
	 * @param preparation 每次迭代均创建同一业务主键的准备函数
	 * @param target 仅执行查询的目标
	 * @param agent 使用本地模型网关和真实对象检索的助手
	 * @return 已运行的套件
	 */
	private String verifySuite(String preparation, String target, String agent) {
		String suite = call(SUITES + "/create", """
				{"version":0,"definition":{"name":"共享订单场景","targets":[
				 {"name":"统计订单","kind":"LOGIC","resourceId":"%s","release":1,"bindings":{}},
				 {"name":"查阅订单","kind":"AGENT","resourceId":"%s","release":1,"bindings":{"question":"issue"}}],
				 "cases":[{"name":"创建订单后计数","values":{"code":"shared-order","client":"shared-client","answer":"1",
				  "issue":"请查阅这批订单","reply":"模拟回答"},
				  "scenario":{"mode":"ONTOLOGY","setup":[],"inputs":{},"expected":[],
				   "preparation":{"resourceId":"%s","release":1,"bindings":{"orderNo":"code","clientName":"client"}}}}],
				 "metrics":[{"name":"订单数","matchMode":"EXACT","block":"","expectedColumn":"answer","targets":[1],
				  "ignoreCase":false,"ignoreWhitespace":false},
				  {"name":"助手答复","matchMode":"EXACT","block":"","expectedColumn":"reply","targets":[2],
				  "ignoreCase":false,"ignoreWhitespace":false}]}}
				""".formatted(target, agent, preparation)).get("id").asString();
		var results = call(SUITES + "/" + suite + "/run", """
				{"version":1,"confirmed":true,"graderConfirmed":false,"caseNumber":0,"iterations":2,"targets":[1,2]}
				""").get("results");
		assertThat(results.size()).isEqualTo(4);
		int samples = 0;
		for (var result : results) {
			assertThat(result.get("status").asString()).isEqualTo("PASSED");
			assertThat(result.at("/metrics/0/status").asString()).isEqualTo("PASSED");
			if ("AGENT".equals(result.at("/target/kind").asString())) {
				var trace = call(AGENT + "/" + agent + "/runs/" + result.get("requestId").asString() + "/trace", null);
				for (var span : trace.get("spans")) {
					if ("OBJECT_SET".equals(span.get("kind").asString())) {
						assertThat(span.get("output").asString()).isEqualTo("可见样本 1 项");
						samples++;
					}
				}
			}
		}
		assertThat(samples).isEqualTo(2);
		return suite;
	}

	/** 独立评估集只取全量执行，权限筛选必须包含准备函数且不能泄漏样本。 */
	private void verifyLineage(AuthenticatedIdentity actor, String preparation, String target, String agent,
			String suite, String set) {
		var provider = this.context.getBean(AipLineageProvider.class);
		var permissions = Set.of("aip:logic:read", "aip:agent:read", "object:type:read", "object:instance:read",
				"object:set:read");
		var graph = provider.nodes(actor, permissions, 100);
		var node = graph.stream().filter(n -> n.id().equals(suite)).findFirst().orElseThrow();
		assertThat(node.kind()).isEqualTo("EVAL_SUITE");
		assertThat(node.inputs()).containsExactlyInAnyOrder(new LineageInputDTO("AI_LOGIC", preparation, 1, "准备函数"),
				new LineageInputDTO("AI_LOGIC", target, 1, "评估目标"), new LineageInputDTO("AGENT", agent, 1, "评估目标"));
		assertThat(node.evaluation().passed()).isEqualTo(2);
		assertThat(node.evaluation().total()).isEqualTo(2);
		assertThat(node.evaluation().runId()).isNotBlank();
		var pinned = call(SUITES + "/" + suite + "/runs?runId=" + node.evaluation().runId(), null);
		assertThat(pinned.toString()).contains(node.evaluation().runId());
		assertThat(graph.stream().filter(n -> n.id().equals(target)).findFirst().orElseThrow().inputs())
			.contains(new LineageInputDTO("SET", set, 1, "函数集合参数"));
		assertThat(graph.toString()).doesNotContain("shared-order", "shared-client", "请查阅这批订单");
		assertThat(provider.nodes(actor, Set.of("aip:agent:read"), 100)).noneMatch(n -> n.kind().equals("EVAL_SUITE"));
		call(SUITES + "/" + suite + "/run", """
				{"version":1,"confirmed":true,"graderConfirmed":false,"caseNumber":1,"iterations":1,"targets":[1,2]}
				""");
		assertThat(provider.nodes(actor, permissions, 100)).contains(node);
		verifyModelAccess(actor, provider);
	}

	/** 模型边只包含公开名称和版本，执行人无权检索停用项。 */
	private void verifyModelAccess(AuthenticatedIdentity actor, AipLineageProvider provider) {
		this.context.getBean(DSLContext.class).execute("""
				insert into ont_llm_provider(id,name,endpoint,models,enabled,version,create_time)
				values ('fe2e723c-7844-409d-93e9-bc89ce78b790','测试模型','private_url','test',true,0,now()),
				       ('disabled','禁用模型','private_url','old',false,2,now())
				""");
		assertThat(provider.nodes(actor, Set.of("system:llm-provider:execute"), 100)).extracting(n -> n.name())
			.containsExactly("测试模型 · test");
		assertThat(provider.nodes(actor, Set.of("system:llm-provider:read"), 100)).extracting(n -> n.name())
			.containsExactlyInAnyOrder("测试模型 · test", "禁用模型 · old");
		var graph = call("/api/lineage/graph", null).toString();
		assertThat(graph).contains("助手模型", "读取属性", "写入属性", "共享订单场景")
			.doesNotContain("private_url", "shared-client", "shared-order");
	}

	/**
	 * @param path 请求地址
	 * @param body 请求体
	 * @return 业务响应
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(this.context, path, body, 200)).get("data");
	}

}
