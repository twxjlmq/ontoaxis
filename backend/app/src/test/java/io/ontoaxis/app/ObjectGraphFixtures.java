package io.ontoaxis.app;

import java.util.List;
import java.util.UUID;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.integration.Neo4jProjectionClient;
import io.ontoaxis.object.repository.impl.JooqGraphProjectionRepository;
import io.ontoaxis.object.service.impl.GraphProjectionService;
import io.ontoaxis.object.service.impl.GraphQueryService;
import io.ontoaxis.object.service.impl.GraphSnapshotService;
import org.jooq.DSLContext;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.GraphDatabase;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 仅用于临时容器的一至三跳路径及重建验收。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObjectGraphFixtures {

	/**
	 * 仅提供隔离图数据库的静态测试入口。
	 */
	private ObjectGraphFixtures() {
	}

	/**
	 * 创建固定单链，对照投影追平前后的结果，并验证重建和降级。
	 * @param context 同时连接两个隔离容器的测试上下文
	 * @param actor 已授权的对象负责人
	 */
	static void verify(AssertableApplicationContext context, AuthenticatedIdentity actor) {
		var db = context.getBean(DSLContext.class);
		var service = context.getBean(GraphProjectionService.class);
		var graph = context.getBean(Neo4jProjectionClient.class);
		var projection = context.getBean(JooqGraphProjectionRepository.class);
		var queries = context.getBean(GraphQueryService.class);
		var json = new JsonMapper();
		UUID[] types = new UUID[4];
		UUID[] nodes = new UUID[4];
		UUID[] links = new UUID[3];
		for (int i = 0; i < 4; i++) {
			types[i] = UUID.randomUUID();
			nodes[i] = createNode(db, actor, types[i], "Object" + i);
			if (i > 0) {
				links[i - 1] = UUID.randomUUID();
				createEdge(db, actor, links[i - 1], types[i - 1], types[i], nodes[i - 1], nodes[i], "Link" + i);
			}
		}
		var request = new GraphQueryDTO(nodes[0].toString(),
				List.of(links[0].toString(), links[1].toString(), links[2].toString()), List.of(false, false, false), 1,
				10);
		String path = "/api/object/graph/paths";
		GraphViewFixtures.verify(context, request);
		var pg = json.readTree(http(context, path, json.writeValueAsString(request), 200)).get("data");
		assertThat(pg.get("plan").asString()).isEqualTo("POSTGRESQL");
		assertThat(pg.at("/paths/0/nodes/3/title").asString()).isEqualTo("Object3");
		GraphPerformanceFixtures.sample(context, request, "POSTGRESQL", pg.get("paths"));
		var batch = projection.claim().orElseThrow();
		var events = projection.events(batch, 500);
		long end = graph.apply(batch, events);
		// 图提交成功，PG 确认前重投完全相同的批次。
		assertThat(graph.apply(batch, events)).isEqualTo(end);
		assertThat(projection.confirm(batch, end)).isTrue();
		assertThat(projection.confirm(batch, end)).isFalse();
		var result = json.readTree(http(context, path, json.writeValueAsString(request), 200)).get("data");
		assertThat(result.get("plan").asString()).isEqualTo("NEO4J");
		assertThat(result.get("paths")).isEqualTo(pg.get("paths"));
		assertThat(result.get("total")).isEqualTo(pg.get("total"));
		GraphPerformanceFixtures.sample(context, request, "NEO4J", pg.get("paths"));
		verifyPaths(context, actor, request, nodes);
		var reverse = new GraphQueryDTO(nodes[3].toString(), request.linkTypeIds().reversed(),
				List.of(true, true, true), 1, 10);
		assertThat(queries.query(actor, reverse).paths().getFirst().nodes().getLast().id())
			.isEqualTo(nodes[0].toString());
		assertThatThrownBy(() -> queries.query(new AuthenticatedIdentity(actor.issuer(), "other", "other"), request))
			.hasMessageContaining("无法访问");
		db.execute(
				"update ont_object_type set definition=jsonb_set(definition,'{visibility}',to_jsonb('HIDDEN'::text)) where id=?",
				types[1]);
		http(context, path, json.writeValueAsString(request), 404);
		db.execute(
				"update ont_object_type set definition=jsonb_set(definition,'{visibility}',to_jsonb('NORMAL'::text)) where id=?",
				types[1]);
		var settings = context.getBean(GraphProperties.class);
		var failed = new GraphProperties(true, "bolt://127.0.0.1:1", "unavailable", "unavailable", "neo4j", 10, 100, 1);
		var unavailable = new Neo4jProjectionClient(failed);
		try {
			var fallback = new GraphQueryService(failed, context.getBean(GraphSnapshotService.class), unavailable)
				.query(actor, request);
			assertThat(fallback.plan()).isEqualTo("POSTGRESQL");
			assertThat(fallback.total()).isOne();
		}
		finally {
			unavailable.close();
		}
		http(context, "/api/object/graph/rebuild", "{}", 200);
		service.projectNextBatch();
		assertThat(queries.query(actor, request).plan()).isEqualTo("NEO4J");
		var retired = projection.checkpoint(actor).retired();
		assertThat(retired).isNotNull();
		for (int i = 0; i < 8; i++) {
			var cleanup = projection.claim().orElseThrow();
			assertThat(cleanup.retired()).isEqualTo(retired);
			projection.fail(cleanup);
			// 直接推进测试时钟，保留真实的连续失败计数与租约验证。
			db.execute("update ont_graph_projection set ready_at=now() where id=?", cleanup.id());
		}
		assertThat(service.status(actor).status()).isEqualTo("FAILED");
		assertThat(projection.claim()).isEmpty();
		http(context, "/api/object/graph/rebuild", "{}", 200);
		assertThat(projection.checkpoint(actor).retired()).isEqualTo(retired);
		assertThat(projection.checkpoint(actor).building()).isNotNull();
		http(context, "/api/object/graph/rebuild", "{}", 409);
		db.execute("update ont_link_instance set valid_to=clock_timestamp(),version=version+1 where type_id=?",
				links[1]);
		assertThat(queries.query(actor, request).plan()).isEqualTo("POSTGRESQL");
		assertThat(queries.query(actor, request).total()).isZero();
		for (int i = 0; i < 12; i++)
			service.projectNextBatch();
		assertThat(projection.checkpoint(actor).retired()).isNull();
		assertThat(service.status(actor).status()).isEqualTo("READY");
		assertThat(queries.query(actor, request).plan()).isEqualTo("NEO4J");
		assertThat(queries.query(actor, request).total()).isZero();
		try (var driver = GraphDatabase.driver(settings.uri(),
				AuthTokens.basic(settings.username(), settings.password())); var session = driver.session()) {
			assertThat(session
				.run("MATCH (n:OAInstance) WHERE n.title IS NOT NULL OR n.properties IS NOT NULL RETURN count(n)")
				.single()
				.get(0)
				.asInt()).isZero();
			assertThat(session.run("MATCH (n:OAInstance) RETURN count(n)").single().get(0).asInt()).isEqualTo(4);
			assertThat(session.run("MATCH ()-[r:OA_LINK]->() RETURN count(r)").single().get(0).asInt()).isEqualTo(3);
			long until = db
				.fetchSingle(
						"select (extract(epoch from valid_to)*1000000)::bigint from ont_link_instance where type_id=?",
						links[1])
				.get(0, Long.class);
			assertThat(session.run("MATCH ()-[r:OA_LINK]->() WHERE r.validTo IS NOT NULL RETURN r.validTo")
				.single()
				.get(0)
				.asLong()).isEqualTo(until);
		}
		// 反向走自环时起点和终点相同。三个位置各自使用独立关系，避免重复使用同一条边。
		var loops = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
		for (int i = 0; i < loops.size(); i++)
			createEdge(db, actor, loops.get(i), types[0], types[0], nodes[0], nodes[0], "Loop" + i);
		var self = new GraphQueryDTO(nodes[0].toString(), loops.stream().map(UUID::toString).toList(),
				List.of(true, true, true), 1, 10);
		var pgLoops = queries.query(actor, self);
		assertThat(pgLoops.plan()).isEqualTo("POSTGRESQL");
		assertThat(pgLoops.total()).isOne();
		service.projectNextBatch();
		var graphLoops = queries.query(actor, self);
		assertThat(graphLoops.plan()).isEqualTo("NEO4J");
		assertThat(graphLoops.paths()).isEqualTo(pgLoops.paths());
	}

	/**
	 * 投影追平后核对各跳数使用的通道、方向、目标和标题筛选。
	 * @param context 已授权的隔离测试上下文
	 * @param actor 对象和关联的负责人
	 * @param request 从首个节点出发的三跳请求
	 * @param nodes 从起点到终点依次排列的四个实例标识
	 */
	private static void verifyPaths(AssertableApplicationContext context, AuthenticatedIdentity actor,
			GraphQueryDTO request, UUID[] nodes) {
		var queries = context.getBean(GraphQueryService.class);
		var json = new JsonMapper();
		String path = "/api/object/graph/paths";
		for (int hops = 1; hops <= 3; hops++) {
			var links = request.linkTypeIds().subList(0, hops);
			var directions = request.reverse().subList(0, hops);
			var forward = new GraphQueryDTO(request.startId(), links, directions, 1, 5, "JECT" + hops,
					nodes[hops].toString());
			queries.validate(actor, forward);
			var result = json.readTree(http(context, path, json.writeValueAsString(forward), 200)).get("data");
			assertThat(result.get("plan").asString()).isEqualTo(hops == 3 ? "NEO4J" : "POSTGRESQL");
			assertThat(result.get("total").asLong()).isOne();
			assertThat(result.at("/paths/0/nodes").size()).isEqualTo(hops + 1);
			assertThat(result.at("/paths/0/edgeIds").size()).isEqualTo(hops);
			assertThat(result.at("/paths/0/nodes/" + hops + "/id").asString()).isEqualTo(nodes[hops].toString());
			var reverse = new GraphQueryDTO(nodes[hops].toString(), links.reversed(),
					java.util.Collections.nCopies(hops, true), 1, 5, "Object0", request.startId());
			assertThat(queries.query(actor, reverse).total()).isOne();
			var noTitle = new GraphQueryDTO(request.startId(), links, directions, 1, 5, "%", nodes[hops].toString());
			assertThat(queries.query(actor, noTitle).total()).isZero();
			var wrongType = new GraphQueryDTO(request.startId(), links, directions, 1, 5, "", request.startId());
			assertThat(queries.query(actor, wrongType).total()).isZero();
			assertThatThrownBy(() -> queries.validate(actor, wrongType)).hasMessageContaining("无法访问");
		}
		var sameEdge = new GraphQueryDTO(request.startId(),
				java.util.Collections.nCopies(2, request.linkTypeIds().getFirst()), List.of(false, true), 1, 10);
		assertThat(queries.query(actor, sameEdge).total()).isZero();
	}

	/**
	 * 在临时库创建已发布的类型及一个可见实例。
	 * @param db 隔离业务数据库
	 * @param actor 类型负责人
	 * @param type 本次新建的对象类型标识
	 * @param code 类型编码，同时用作实例标题和业务键
	 * @return 新建的实例标识
	 */
	private static UUID createNode(DSLContext db, AuthenticatedIdentity actor, UUID type, String code) {
		var run = UUID.randomUUID();
		var id = UUID.randomUUID();
		var definition = new JsonMapper()
			.writeValueAsString(java.util.Map.of("code", code, "visibility", "NORMAL", "titleProperty", "name"));
		db.execute(
				"insert into ont_object_type(id,issuer,subject,owner_name,code,definition) values(?,?,?,?,?,cast(? as jsonb))",
				type, actor.issuer(), actor.subject(), "owner", code, definition);
		db.execute(
				"insert into ont_object_type_release(type_id,release_no,definition,schema_json) values(?,1,cast(? as jsonb),'{}')",
				type, definition);
		db.execute(
				"insert into ont_object_sync_run(id,read_id,type_id,release_no,dataset_id,revision,preview,status) values(?,gen_random_uuid(),?,1,gen_random_uuid(),1,false,'SUCCEEDED')",
				run, type);
		db.execute(
				"insert into ont_object_instance(id,type_id,business_key,title,properties,version,run_id,baseline_run_id,release_no) values(?,?,?,?,jsonb_build_object('name',cast(? as text)),1,?,?,1)",
				id, type, code, code, code, run, run);
		return id;
	}

	/**
	 * 在临时库创建已发布的关联类型及一条当前有效的有向关联。
	 * @param db 隔离业务数据库
	 * @param actor 关联负责人
	 * @param type 本次新建的关联类型标识
	 * @param source 起点类型
	 * @param target 终点类型
	 * @param from 起点实例
	 * @param to 终点实例
	 * @param code 关联类型编码
	 */
	private static void createEdge(DSLContext db, AuthenticatedIdentity actor, UUID type, UUID source, UUID target,
			UUID from, UUID to, String code) {
		var run = UUID.randomUUID();
		var definition = new JsonMapper()
			.writeValueAsString(java.util.Map.of("code", code, "sourceTypeId", source, "targetTypeId", target));
		db.execute(
				"insert into ont_link_type(id,issuer,subject,code,source_type_id,target_type_id,definition,version) values(?,?,?,?,?,?,cast(? as jsonb),1)",
				type, actor.issuer(), actor.subject(), code, source, target, definition);
		db.execute("insert into ont_link_type_release(type_id,release_no,definition) values(?,1,cast(? as jsonb))",
				type, definition);
		db.execute(
				"insert into ont_link_sync_run(id,type_id,release_no,read_id,preview,status) values(?,?,1,gen_random_uuid(),false,'SUCCEEDED')",
				run, type);
		db.execute(
				"insert into ont_link_instance(id,type_id,run_id,release_no,source_id,target_id,properties,valid_from) values(gen_random_uuid(),?,?,1,?,?,'{}',now()-interval '1 hour')",
				type, run, from, to);
	}

}
