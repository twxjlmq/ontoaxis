package io.ontoaxis.object.integration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import jakarta.annotation.PreDestroy;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.GraphCheckpointDTO;
import io.ontoaxis.object.dto.GraphEventDTO;
import io.ontoaxis.object.dto.GraphTraversalDTO;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Config;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Session;
import org.neo4j.driver.SessionConfig;
import org.neo4j.driver.TransactionConfig;
import org.springframework.stereotype.Component;

/**
 * 唯一的图库写入入口，连接按需创建，初始化失败由投影服务退避重试。 图中只保存投影代号、稳定标识、版本、事件位置与业务有效期。代号隔离不同负责人及重建批次。
 * 同一写事务先锁代号并读取已提交位置，应用连续事件后提交位置，允许图提交成功而 PG 未确认时重投。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class Neo4jProjectionClient {

	private static final String NODES = """
			UNWIND $events AS e
			MERGE (n:OAInstance {generation:$gen,id:e.id})
			WITH n,e WHERE n.version IS NULL OR (n.version=e.version-1 AND n.typeId=e.typeId)
			SET n = {generation:$gen,id:e.id,typeId:e.typeId,version:e.version,event:e.position,deleted:e.deleted}
			RETURN count(n) AS applied
			""";

	private static final String LINKS = """
			UNWIND $events AS e
			MATCH (a:OAInstance {generation:$gen,id:e.source}), (b:OAInstance {generation:$gen,id:e.target})
			MERGE (a)-[r:OA_LINK {generation:$gen,id:e.id}]->(b)
			WITH r,e WHERE (r.version IS NULL AND e.version=1) OR (r.version=e.version-1 AND r.typeId=e.typeId)
			SET r = {generation:$gen,id:e.id,typeId:e.typeId,version:e.version,event:e.position,
			  validFrom:e.validFrom,validTo:e.validTo}
			RETURN count(r) AS applied
			""";

	private static final String PATHS = """
			MATCH (a:OAInstance {generation:$gen,id:$start})-[x:OA_LINK]-(b:OAInstance)-[y:OA_LINK]-(c:OAInstance)-[z:OA_LINK]-(d:OAInstance)
			WHERE [a.typeId,b.typeId,c.typeId,d.typeId]=$types
			 AND [x.typeId,y.typeId,z.typeId]=$links
			 AND (CASE WHEN $reverse[0] THEN endNode(x) ELSE startNode(x) END)=a
			 AND (CASE WHEN $reverse[1] THEN endNode(y) ELSE startNode(y) END)=b
			 AND (CASE WHEN $reverse[2] THEN endNode(z) ELSE startNode(z) END)=c
			 AND all(n IN [a,b,c,d] WHERE n.generation=$gen AND NOT coalesce(n.deleted,false))
			 AND all(r IN [x,y,z] WHERE r.generation=$gen AND r.validFrom<=$at AND (r.validTo IS NULL OR $at<r.validTo))
			RETURN [x.id,y.id,z.id] AS ids LIMIT $cap
			""";

	private final GraphProperties graphProperties;

	private final TransactionConfig timeout;

	private Driver driver;

	private boolean prepared;

	/**
	 * @param graphProperties 由服务部署者控制的连接信息及资源限制
	 */
	public Neo4jProjectionClient(GraphProperties graphProperties) {
		this.graphProperties = graphProperties;
		this.timeout = TransactionConfig.builder()
			.withTimeout(Duration.ofSeconds(graphProperties.timeoutSeconds()))
			.build();
	}

	/**
	 * @return 当前数据库专用会话，由调用方关闭
	 */
	private synchronized Session session() {
		if (!graphProperties.enabled() || graphProperties.password() == null || graphProperties.password().isBlank())
			throw new IllegalStateException("图库未启用或未提供凭据");
		if (driver == null) {
			var config = Config.builder()
				.withMaxConnectionPoolSize(4)
				.withConnectionTimeout(graphProperties.timeoutSeconds(), TimeUnit.SECONDS)
				.withConnectionAcquisitionTimeout(graphProperties.timeoutSeconds(), TimeUnit.SECONDS)
				.withMaxTransactionRetryTime(0, TimeUnit.SECONDS)
				.build();
			driver = GraphDatabase.driver(graphProperties.uri(),
					AuthTokens.basic(graphProperties.username(), graphProperties.password()), config);
		}
		return driver.session(SessionConfig.forDatabase(graphProperties.database()));
	}

	/**
	 * 仅由受控投影进程初始化唯一约束，不在浏览或状态检查中修改图库。
	 */
	private synchronized void prepare() {
		if (prepared)
			return;
		try (var session = session()) {
			session.run(
					"CREATE CONSTRAINT oa_instance IF NOT EXISTS FOR (n:OAInstance) REQUIRE (n.generation,n.id) IS UNIQUE",
					timeout)
				.consume();
			session.run(
					"CREATE CONSTRAINT oa_projection IF NOT EXISTS FOR (m:OAProjection) REQUIRE m.generation IS UNIQUE",
					timeout)
				.consume();
			prepared = true;
		}
	}

	/**
	 * @param checkpoint 已领取的 PG 租约
	 * @param events 连续业务事件
	 * @return 新的已确认位置
	 */
	public long apply(GraphCheckpointDTO checkpoint, List<GraphEventDTO> events) {
		prepare();
		String gen = checkpoint.target().toString();
		try (var session = session()) {
			return session.executeWrite(tx -> {
				var marker = tx.run("""
						MERGE (m:OAProjection {generation:$gen})
						ON CREATE SET m.position=0
						SET m.mutex=true REMOVE m.mutex
						RETURN m.position AS position
						""", Map.of("gen", gen)).single();
				long offset = marker.get("position").asLong();
				if (offset < checkpoint.cursor() || offset > checkpoint.head() || events.isEmpty())
					throw new IllegalStateException("图投影检查点不连续，请重建");
				var nodes = new ArrayList<Map<String, Object>>();
				var links = new ArrayList<Map<String, Object>>();
				var seen = new java.util.HashSet<String>();
				long end = checkpoint.cursor();
				for (var event : events) {
					if (event.position() != end + 1)
						throw new IllegalStateException("缺少前序事件");
					if (event.position() > offset && !seen.add(event.id()))
						break;
					end = event.position();
					if (end <= offset)
						continue;
					(event.source() == null ? nodes : links).add(parameters(event));
				}
				if (!nodes.isEmpty()
						&& tx.run(NODES, Map.of("gen", gen, "events", nodes)).single().get("applied").asInt() != nodes
							.size())
					throw new IllegalStateException("对象版本不连续");
				if (!links.isEmpty()
						&& tx.run(LINKS, Map.of("gen", gen, "events", links)).single().get("applied").asInt() != links
							.size())
					throw new IllegalStateException("关联端点缺失或版本不连续");
				if (end > offset)
					tx.run("MATCH (m:OAProjection {generation:$gen}) SET m.position=$end",
							Map.of("gen", gen, "end", end))
						.consume();
				return end;
			}, timeout);
		}
	}

	/**
	 * @param event PG 已提交事件
	 * @return 白名单内的图属性参数
	 */
	private Map<String, Object> parameters(GraphEventDTO event) {
		var values = new HashMap<String, Object>();
		values.put("id", event.id());
		values.put("typeId", event.type());
		values.put("version", event.version());
		values.put("position", event.position());
		if (event.deleted())
			values.put("deleted", true);
		if (event.source() != null) {
			values.put("source", event.source());
			values.put("target", event.target());
			values.put("validFrom", event.validFrom());
			values.put("validTo", event.validTo());
		}
		return values;
	}

	/**
	 * @param traversal 已校验的路径类型和起点
	 * @return 当前有效候选边标识，最多允许上限加一用于检测截断
	 */
	public List<List<String>> paths(GraphTraversalDTO traversal) {
		var checkpoint = traversal.checkpoint();
		var args = Map.<String, Object>of("gen", checkpoint.generation().toString(), "start",
				traversal.start().toString(), "types", traversal.types(), "links",
				traversal.links().stream().map(UUID::toString).toList(), "reverse", traversal.reverse(), "at",
				traversal.at(), "cap", graphProperties.maxPaths() + 1);
		try (var session = session()) {
			return session.executeRead(tx -> {
				if (!tx
					.run("MATCH (m:OAProjection {generation:$gen,position:$position}) RETURN m.position",
							Map.of("gen", checkpoint.generation().toString(), "position", checkpoint.progress()))
					.hasNext())
					throw new IllegalStateException("图库进度与读取范围不一致");
				return tx.run(PATHS, args).list(row -> row.get("ids").asList(v -> v.asString()));
			}, timeout);
		}
	}

	/**
	 * @param checkpoint 当前 PG 进度
	 * @return 图服务可用且位置匹配
	 */
	public boolean available(GraphCheckpointDTO checkpoint) {
		try (var session = session()) {
			if (checkpoint == null || !checkpoint.current())
				return session.run("RETURN 1", timeout).single().get(0).asInt() == 1;
			return session
				.run("MATCH (m:OAProjection {generation:$gen,position:$position}) RETURN count(m)",
						Map.of("gen", checkpoint.generation().toString(), "position", checkpoint.progress()), timeout)
				.single()
				.get(0)
				.asInt() == 1;
		}
	}

	/**
	 * @param generation 已下线的代号，仅清理本系统的该代投影
	 * @return 旧代号清理完毕
	 */
	public boolean retire(UUID generation) {
		try (var session = session()) {
			return session.executeWrite(tx -> {
				var params = Map.<String, Object>of("gen", generation.toString(), "cap", graphProperties.batchSize());
				if (tx
					.run("MATCH ()-[r:OA_LINK {generation:$gen}]->() WITH r LIMIT $cap DELETE r RETURN count(*)",
							params)
					.single()
					.get(0)
					.asInt() > 0)
					return false;
				if (tx.run("MATCH (n:OAInstance {generation:$gen}) WITH n LIMIT $cap DELETE n RETURN count(*)", params)
					.single()
					.get(0)
					.asInt() > 0)
					return false;
				tx.run("MATCH (m:OAProjection {generation:$gen}) DELETE m", params).consume();
				return true;
			}, timeout);
		}
	}

	/**
	 * 随应用关闭连接池。
	 */
	@PreDestroy
	public synchronized void close() {
		if (driver != null)
			driver.close();
		driver = null;
		prepared = false;
	}

}
