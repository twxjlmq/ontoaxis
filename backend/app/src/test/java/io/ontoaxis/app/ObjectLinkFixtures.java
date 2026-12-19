package io.ontoaxis.app;

import java.util.UUID;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.service.impl.LinkSyncService;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 使用隔离 PostgreSQL 容器模拟两个已同步对象类型，验证双向浏览、差异提交、断链和历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObjectLinkFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String BASE = "/api/object/link";

	private ObjectLinkFixtures() {
	}

	/**
	 * 通过真实的两列已发布数据集匹配同类型对象端点，测试关系读取与版本保留。
	 * @param context 真实应用测试上下文
	 * @param datasetId 关系数据集标识
	 * @param instanceType 已同步的对象类型标识
	 */
	static void verifyDataset(AssertableApplicationContext context, String datasetId, String instanceType) {
		String body = """
				{"version":0,"definition":{"code":"MigrationAssociation","forwardName":"关联迁移","reverseName":"来源迁移",
				"description":"","mode":"DATASET","cardinality":"MANY_TO_MANY","sourceTypeId":"%s","targetTypeId":"%s",
				"sourceField":"installed_rank","targetField":"target","datasetId":"%s","revision":1,"attributes":{"rank":"installed_rank"}}}
				"""
			.formatted(instanceType, instanceType, datasetId);
		String id = JSON.readTree(http(context, BASE + "/create", body, 200)).at("/data/id").asString();
		assertThat(http(context, "/api/dataset/definition/" + datasetId + "/mappings", null, 200))
			.contains("MigrationAssociation");
		String path = BASE + "/" + id;
		JsonNode preview = run(context, path, true);
		assertThat(preview.get("status").asString()).as(preview.toString()).isEqualTo("SUCCEEDED");
		int matches = preview.get("matched").asInt();
		assertThat(matches).isPositive();
		assertThat(run(context, path, false).get("created").asInt()).isEqualTo(matches);
		String incremental = """
				{"version":1,"runId":"%s","preview":false,"cursorField":"installed_rank"}
				""";
		for (int index = 0; index < 2; index++) {
			String request = incremental.formatted(UUID.randomUUID());
			var delta = JSON.readTree(http(context, path + "/sync", request, 200)).path("data");
			assertThat(delta.path("status").asString()).as(delta.toString()).isEqualTo("SUCCEEDED");
			assertThat(delta.path("matched").asInt()).isEqualTo(index == 0 ? matches : 1);
			assertThat(delta.path("cursorValue").asString()).isNotEmpty();
			assertThat(delta.path("created").asInt()).isZero();
			assertThat(delta.path("ended").asInt()).isZero();
		}

		var results = JSON.readTree(http(context, BASE + "/instances?typeId=" + id, null, 200)).get("data");
		assertThat(results.get("total").asInt()).isEqualTo(matches);
		assertThat(results.at("/items/0/sourceId")).isEqualTo(results.at("/items/0/targetId"));
		assertThat(results.at("/items/0/properties/rank").asString()).isNotBlank();
		assertThat(run(context, path, false).get("created").asInt()).isZero();
		http(context, path + "/update",
				body.replace("\"version\":0", "\"version\":1").replace("\"revision\":1", "\"revision\":2"), 422);
	}

	/**
	 * 由访问管理测试预先初始化管理员。
	 * @param context 具备真实事务代理的应用上下文
	 * @param actor 当前管理员
	 */
	static void verify(AssertableApplicationContext context, AuthenticatedIdentity actor) {
		var db = context.getBean(DSLContext.class);
		String orders = type(context, "LinkOrder");
		String clients = type(context, "LinkClient");
		String order = instance(db, orders, "order-1", "alice");
		String alice = instance(db, clients, "alice", "");
		String bob = instance(db, clients, "bob", "");
		String body = """
				{"version":0,"definition":{"code":"OrderClient","forwardName":"所属客户","reverseName":"订单","description":"",
				 "mode":"FOREIGN_KEY","cardinality":"MANY_TO_ONE","sourceTypeId":"%s","targetTypeId":"%s",
				 "sourceField":"client","targetField":"number","datasetId":"","revision":0,"attributes":{"ref":"client"}}}
				"""
			.formatted(orders, clients);
		String id = JSON.readTree(http(context, BASE + "/create", body, 200)).at("/data/id").asString();
		String path = BASE + "/" + id;
		String edges = BASE + "/instances?typeId=" + id;
		assertThat(http(context, BASE + "/list?objectTypeId=" + clients, null, 200)).contains(id);
		http(context, "/api/object/type/" + orders + "/delete", "{\"version\":1}", 409);
		assertThat(run(context, path, true).get("created").asInt()).isOne();
		assertThat(JSON.readTree(http(context, edges, null, 200)).at("/data/total").asInt()).isZero();
		assertThat(run(context, path, false).get("created").asInt()).isOne();
		assertThat(run(context, path, false).get("created").asInt()).isZero();
		assertThat(http(context, BASE + "/instances?objectId=" + alice, null, 200)).contains(order, "alice", "所属客户");
		assertThat(http(context, BASE + "/instances?objectId=" + order, null, 200)).contains(alice);
		assertThat(context.getBean(LinkSyncService.class)
			.instances(new AuthenticatedIdentity(actor.issuer(), "foreign", "foreign"), id, "", false, false, 1, 10)
			.total()).isZero();
		db.execute("update ont_object_instance set deletion_candidate=true where id=cast(? as uuid)", order);
		assertThat(run(context, path, false).toString()).contains("FAILED", "待删除");
		assertThat(http(context, edges, null, 200)).contains(alice);
		db.execute("update ont_object_instance set deletion_candidate=false where id=cast(? as uuid)", order);
		change(db, order, "missing");
		assertThat(run(context, path, false).toString()).contains("FAILED", "缺失");
		assertThat(http(context, edges, null, 200)).contains(alice);
		change(db, order, "bob");
		db.execute("alter table ont_link_instance add constraint reject_new_link check (version>1) not valid");
		try {
			assertThat(run(context, path, false).get("status").asString()).isEqualTo("FAILED");
			assertThat(http(context, edges, null, 200)).contains(alice);
		}
		finally {
			db.execute("alter table ont_link_instance drop constraint reject_new_link");
		}
		var changed = run(context, path, false);
		assertThat(changed.get("created").asInt()).isOne();
		assertThat(changed.get("ended").asInt()).isOne();
		var current = JSON.readTree(http(context, edges, null, 200)).at("/data/items/0");
		var prior = JSON.readTree(http(context, edges + "&history=true", null, 200)).at("/data/items/0");
		assertThat(current.get("targetId").asString()).isEqualTo(bob);
		assertThat(prior.get("targetId").asString()).isEqualTo(alice);
		assertThat(prior.get("validTo")).isEqualTo(current.get("validFrom"));
		assertThat(prior.at("/properties/ref").asString()).isEqualTo("alice");
		var changedDefinition = body.replace("\"version\":0", "\"version\":1").replace("{\"ref\":\"client\"}", "{}");
		http(context, path + "/update", changedDefinition, 200);
		http(context, path + "/update", changedDefinition, 409);
		assertThat(
				JSON.readTree(http(context, edges + "&history=true", null, 200)).at("/data/items/0/properties").size())
			.isZero();
		assertThat(http(context, path + "/detail?release=1", null, 200)).contains("\"ref\":\"client\"");
		String unlink = BASE + "/instances/" + current.get("id").asString() + "/unlink";
		http(context, unlink, "{\"version\":1}", 200);
		http(context, unlink, "{\"version\":1}", 409);
		assertThat(JSON.readTree(http(context, edges, null, 200)).at("/data/total").asInt()).isZero();
		assertThat(JSON.readTree(http(context, edges + "&history=true", null, 200)).at("/data/total").asInt())
			.isEqualTo(2);
		http(context, path + "/delete", "{\"version\":2}", 409);
		// 同一客户有两笔订单，一对一应拒绝，一对多应从订单端取外键并交换方向。
		instance(db, orders, "order-2", "bob");
		String restricted = body.replace("OrderClient", "ExclusiveClient").replace("MANY_TO_ONE", "ONE_TO_ONE");
		String one = JSON.readTree(http(context, BASE + "/create", restricted, 200)).at("/data/id").asString();
		assertThat(run(context, BASE + "/" + one, false).toString()).contains("FAILED", "违反基数");
		String reversed = """
				{"version":0,"definition":{"code":"ClientOrders","forwardName":"客户订单","reverseName":"下单客户",
				 "description":"","mode":"FOREIGN_KEY","cardinality":"ONE_TO_MANY","sourceTypeId":"%s","targetTypeId":"%s",
				 "sourceField":"number","targetField":"client","datasetId":"","revision":0,"attributes":{}}}
				"""
			.formatted(clients, orders);
		String many = JSON.readTree(http(context, BASE + "/create", reversed, 200)).at("/data/id").asString();
		assertThat(run(context, BASE + "/" + many, false).get("created").asInt()).isEqualTo(2);
		var rows = JSON.readTree(http(context, BASE + "/instances?typeId=" + many, null, 200)).at("/data/items");
		assertThat(rows.get(0).get("sourceId").asString()).isEqualTo(bob);
		assertThat(rows.get(1).get("sourceId").asString()).isEqualTo(bob);
		assertThat(db.fetchSingle("select count(*) from ont_link_sync_stage").get(0, Integer.class)).isZero();
	}

	private static JsonNode run(AssertableApplicationContext context, String path, boolean preview) {
		String body = """
				{"version":1,"runId":"%s","preview":%s}
				""".formatted(UUID.randomUUID(), preview);
		var result = JSON.readTree(http(context, path + "/sync", body, 200)).get("data");
		assertThat(JSON.readTree(http(context, path + "/sync", body, 200)).get("data")).isEqualTo(result);
		return result;
	}

	static String type(AssertableApplicationContext context, String code) {
		return type(context, code, "");
	}

	static String type(AssertableApplicationContext context, String code, String referenceType) {
		String client = property("client", false);
		if (!referenceType.isBlank())
			client = client.replace("STRING", "REFERENCE")
				.replace("\"referenceTypeId\":\"\"", "\"referenceTypeId\":\"" + referenceType + "\"");
		String body = """
				{"version":0,"definition":{"code":"%s","name":"%s","pluralName":"%s","description":"",
				"status":"EXPERIMENTAL","visibility":"NORMAL","color":"#2463EB","icon":"lucide:boxes",
				"deprecationDate":"","deprecationReason":"","replacementId":"","titleProperty":"number","identity":["number"],
				"datasetId":"","revision":0,"properties":[%s,%s]}}
				"""
			.formatted(code, code, code, property("number", true), client);
		return JSON.readTree(http(context, "/api/object/type/standalone/create", body, 200))
			.at("/data/summary/id")
			.asString();
	}

	private static String property(String code, boolean required) {
		return """
				{"code":"%s","name":"%s","type":"STRING","required":%s,"options":[],"defaultValue":"","precision":0,"scale":0,
				"unit":"","description":"","display":"TEXT","indexed":true,"source":"ACTION","field":"","referenceTypeId":""}
				"""
			.formatted(code, code, required);
	}

	static String instance(DSLContext db, String typeId, String key, String client) {
		var type = UUID.fromString(typeId);
		var run = UUID.randomUUID();
		var id = UUID.randomUUID();
		db.execute(
				"""
						 insert into ont_object_sync_run(id,read_id,type_id,release_no,dataset_id,revision,preview,status,finished_at)
						 values(?,gen_random_uuid(),?,1,gen_random_uuid(),1,false,'SUCCEEDED',now())
						""",
				run, type);
		db.execute(
				"""
						 insert into ont_object_instance(id,type_id,business_key,title,properties,version,run_id,baseline_run_id,release_no)
						 values(?,?,?,?,jsonb_build_object('number',cast(? as text),'client',cast(? as text)),1,?,?,1)
						""",
				id, type, key, key, key, client, run, run);
		return id.toString();
	}

	private static void change(DSLContext db, String order, String client) {
		db.execute(
				"update ont_object_instance set properties=properties || jsonb_build_object('client',cast(? as text)),version=version+1 where id=?",
				client, UUID.fromString(order));
	}

}
