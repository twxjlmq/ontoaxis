package io.ontoaxis.app;

import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 通过真实请求身份和 PostgreSQL 验证人工知识生命周期与对象引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class WikiFixtures {

	private static final String ROOT = "/api/wiki/article";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	/** 复用业务隔离库和 MVC 环境。 */
	WikiFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/** 已发布正文只随新发布切换，来源不可见时反查和普通检索都不可泄露。 */
	void verify() {
		String type = ObjectLinkFixtures.type(this.context, "WikiOrder");
		String body = """
				{"version":%d,"definition":{"title":"订单编号","aliases":["单号"],"category":"TERM","topic":"订单",
				"body":"%s","scope":"订单管理","source":"订单规范第一节","validFrom":"","validUntil":"",
				"references":[{"kind":"PROPERTY","refId":"%s","property":"number"}]}}
				""";
		var draft = call("/create", body.formatted(0, "初始定义", type).replace("订单管理", "订单管理 Order number"));
		String path = "/" + draft.at("/summary/id").asString();
		String published = "/list?published=true&kind=PROPERTY&property=number&refId=" + type;
		assertThat(call(published, null).get("total").asInt()).isZero();
		assertThat(call("/topics", null).get(0).asString()).isEqualTo("订单");
		call(path + "/submit", version(1));
		call(path + "/reject", version(2));
		call(path + "/submit", version(3));
		var first = call(path + "/publish", version(4));
		assertThat(first.at("/summary/release").asLong()).isOne();
		assertThat(call(published, null).get("total").asInt()).isOne();
		http(this.context, ROOT + path + "/update", body.formatted(1, "冲突草稿", type), 409);
		call(path + "/update", body.formatted(5, "新定义", type).replace("订单管理", "订单管理 Order number"));
		assertThat(call(path + "/detail?release=1", null).at("/definition/body").asString()).isEqualTo("初始定义");
		assertThat(call(published, null).at("/items/0/release").asLong()).isOne();
		call(path + "/submit", version(6));
		call(path + "/publish", version(7));
		assertThat(call(path + "/history", null).get("total").asInt()).isEqualTo(2);
		assertThat(call(published, null).at("/items/0/release").asLong()).isEqualTo(2);
		String lexical = """
				{"query":"number order","providerId":"","version":0,"model":"","confirmed":false}
				""";
		assertThat(JSON.readTree(http(context, "/api/wiki/retrieval/search", lexical, 200))
			.at("/data/0/keywordRank")
			.asInt()).isOne();
		String index = "/api/wiki/retrieval" + path + "/index";
		String request = """
				{"release":2,"providerId":"provider","version":2,"model":"embedding","confirmed":true}
				""";
		http(context, index, request.replace("true", "false"), 422);
		http(context, index, request, 200);
		assertThat(hybrid("语义召回", 2).at("/0/id").asString()).isEqualTo(path.substring(1));
		assertThat(hybrid("语义召回", 3).size()).isZero();
		assertThat(hybrid("订单编号", 2).at("/0/keywordRank").asInt()).isOne();
		assertThat(hybrid("订单编号", 2).at("/0/vectorRank").asInt()).isOne();
		call(path + "/retire", version(8));
		assertThat(hybrid("语义召回", 2).size()).isZero();
		assertThat(call(published, null).get("total").asInt()).isZero();
		String independent = body
			.formatted(0,
					"【PDF 原件 00000000-0000-0000-0000-000000000001】\\n【PDF 第 1 页】\\n" + "资料".repeat(1200)
							+ "\\n【PDF 第 2 页】\\n退款凭证",
					type)
			.replace("订单编号", "业务编号");
		String second = "/" + call("/create", independent).at("/summary/id").asString();
		call(second + "/submit", version(1));
		call(second + "/publish", version(2));
		assertThat(call(published, null).get("total").asInt()).isOne();
		var unindexed = JSON
			.readTree(http(context, "/api/wiki/retrieval/search", lexical.replace("number order", "退款凭证"), 200))
			.at("/data/0");
		assertThat(unindexed.at("/page").asInt()).isEqualTo(2);
		assertThat(unindexed.at("/start").asInt()).isGreaterThan(2000);
		assertThat(unindexed.at("/excerpt").asString()).isEqualTo("退款凭证");
		assertThat(JSON
			.readTree(http(context, "/api/wiki/retrieval/search", lexical.replace("number order", "000000000001"), 200))
			.at("/data")
			.size()).isZero();
		assertThat(
				JSON.readTree(http(context, "/api/wiki/retrieval/search", lexical.replace("number order", "业务编号"), 200))
					.at("/data/0/excerpt")
					.asString())
			.startsWith("资料");
		String secondIndex = "/api/wiki/retrieval" + second + "/index";
		String legacy = request.replace("\"release\":2", "\"release\":1");
		http(context, secondIndex, legacy, 422);
		String full = legacy.replace("\"confirmed\":true", "\"confirmed\":true,\"fullText\":true");
		http(context, secondIndex, full, 200);
		http(context, secondIndex, full, 200);
		var evidence = hybrid("退款凭证", 2);
		assertThat(evidence.size()).isOne();
		assertThat(evidence.at("/0/page").asInt()).isEqualTo(2);
		assertThat(evidence.at("/0/start").asInt()).isGreaterThan(2000);
		assertThat(evidence.at("/0/excerpt").asString()).isEqualTo("退款凭证");
		assertThat(hybrid("语义召回", 2).at("/0/id").asString()).isEqualTo(second.substring(1));
		String third = "/" + call("/create", body.formatted(0, "另一种定义", type).replace("订单编号", "对比编号")).at("/summary/id")
			.asString();
		call(third + "/submit", version(1));
		call(third + "/publish", version(2));
		String compare = """
				{"id":"%s","release":1,"otherId":"%s","otherRelease":1,"providerId":"provider","version":2,"model":"chat","confirmed":true}
				"""
			.formatted(second.substring(1), third.substring(1));
		assertThat(JSON.readTree(http(context, "/api/wiki/retrieval/compare", compare, 200)).path("data").asString())
			.isEqualTo("模拟回答");
		this.context.getBean(DSLContext.class)
			.execute("update ont_object_type set deleted_at=now() where id=?::uuid", type);
		assertThat(call("/list?published=true", null).get("total").asInt()).isZero();
		assertThat(call("/topics", null).size()).isZero();
		http(this.context, ROOT + second + "/detail?release=1", null, 404);
		assertThat(hybrid("业务编号", 2).size()).isZero();
		http(context, "/api/wiki/retrieval/compare", compare, 404);
	}

	/** 在同一模型注册版本内匹配可见发布词条。 */
	private JsonNode hybrid(String query, long version) {
		String body = """
				{"query":"%s","providerId":"provider","version":%d,"model":"embedding","confirmed":true}
				""".formatted(query, version);
		return JSON.readTree(http(context, "/api/wiki/retrieval/search", body, 200)).path("data");
	}

	/** 提交固定工作版本和处理意见。 */
	private String version(long version) {
		return "{\"version\":" + version + ",\"comment\":\"已核对来源\"}";
	}

	/** 读取成功响应的数据区。 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(this.context, ROOT + path, body, 200)).get("data");
	}

}
