package io.ontoaxis.object.repository.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import io.ontoaxis.object.dto.GraphCheckpointDTO;
import io.ontoaxis.object.dto.GraphNodeDTO;
import io.ontoaxis.object.dto.GraphPathDTO;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphTraversalDTO;
import io.ontoaxis.object.dto.GraphViewDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 一至三跳遍历先核对类型链与可见范围，再在 PG 中批量取回路径和当前可见标题。 混合计划使用图库候选边的主键联查，PG 独立计划使用端点查找，均采用同一时点与相同权限条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqGraphQueryRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String PATHS = """
			allowed as (
			 select id,definition->>'titleProperty' as title_code from ont_object_type
			 where issuer=? and subject=? and deleted_at is null and definition->>'visibility'<>'HIDDEN'
			), settings as (
			 select ?::timestamptz at_time,?::jsonb candidates
			)
			select n0.id,n0.type_id,coalesce(nullif(n0.properties->>t0.title_code,''),n0.business_key)
			%s
			from settings s
			join endpoints n0 on n0.id=? and n0.type_id=? and n0.deleted_at is null
			join allowed t0 on t0.id=n0.type_id
			left join lateral jsonb_array_elements(s.candidates) path on true
			%s
			limit ?
			""";

	private static final String STEP_FIELDS = """
			,e%1$s.id,n%1$s.id,n%1$s.type_id,coalesce(nullif(n%1$s.properties->>t%1$s.title_code,''),n%1$s.business_key)
			""";

	// 仅替换受控的步序和固定端点列名，所有业务参数仍通过占位符绑定。
	private static final String STEP_JOINS = """
			join ont_link_instance e%1$s on e%1$s.type_id=? and e%1$s.%3$s=n%2$s.id
			 and (s.candidates is null or e%1$s.id=(path.value->>%2$s)::uuid)
			 and e%1$s.valid_from<=s.at_time and (e%1$s.valid_to is null or s.at_time<e%1$s.valid_to)
			join endpoints n%1$s on n%1$s.id=e%1$s.%4$s and n%1$s.type_id=? and n%1$s.deleted_at is null
			join allowed t%1$s on t%1$s.id=n%1$s.type_id
			""";

	private final GraphProperties graphProperties;

	/**
	 * @param context PG 数据源，生成接口文档时可缺省
	 * @param graphProperties 超时与候选限制
	 */
	public JooqGraphQueryRepository(Optional<DSLContext> context, GraphProperties graphProperties) {
		super(context, () -> new BusinessException(503, "GRAPH_STORAGE", "关联查询暂不可用"));
		this.graphProperties = graphProperties;
	}

	/**
	 * @param actor 可信负责人
	 * @param query 关联类型链与逐跳方向
	 * @param checkpoint 同一快照中的投影状态
	 * @param plans 当前对象行策略
	 * @param at 第一次查询用数据库时间，二次验证沿用该时点
	 * @return 端点与关系类型全部通过范围检查的遍历
	 */
	public GraphTraversalDTO validate(AuthenticatedIdentity actor, GraphQueryDTO query, GraphCheckpointDTO checkpoint,
			Long at, Map<String, ObjectSecurityPlanDTO> plans) {
		var db = requireDslContext();
		UUID start = parseUuid(query.startId());
		var links = query.linkTypeIds().stream().map(this::parseUuid).toList();
		var args = new ArrayList<Object>();
		var cte = ObjectEndpointScope.endpoints(db, plans, args);
		java.util.Collections.addAll(args, start, actor.issuer(), actor.subject());
		var row = db.fetchOne(
				"with " + cte
						+ """
								select i.type_id,(extract(epoch from statement_timestamp())*1000000)::bigint
								from endpoints i join ont_object_type t on i.type_id=t.id
								where i.id=? and i.deleted_at is null and t.issuer=? and t.subject=? and t.deleted_at is null and t.definition->>'visibility'<>'HIDDEN'
								""",
				args.toArray());
		if (row == null)
			throw missing();
		var types = typeChain(row.get(0, String.class), links, query.reverse(), linkTypes(actor, links));
		if (types.isEmpty())
			throw missing();
		return new GraphTraversalDTO(start, links, types, query.reverse(), at == null ? row.get(1, Long.class) : at,
				checkpoint);
	}

	/**
	 * 共同起点与所有指定终点只查询一次，所有路径共用已授权的关联类型；无需访问对象业务属性。
	 * @param actor 可信负责人
	 * @param startId 共同起点
	 * @param plans 当前对象行策略
	 * @param views 同一快照下当前负责人保存的视图
	 * @return 仍可打开的视图标识
	 */
	public Set<String> accessibleViews(AuthenticatedIdentity actor, String startId, List<GraphViewDTO> views,
			Map<String, ObjectSecurityPlanDTO> plans) {
		var start = parseUuid(startId);
		var objects = new HashSet<UUID>();
		var links = new HashSet<UUID>();
		objects.add(start);
		for (var view : views) {
			var query = view.query();
			query.linkTypeIds().forEach(id -> links.add(parseUuid(id)));
			if (!query.targetId().isEmpty())
				objects.add(parseUuid(query.targetId()));
		}
		var args = new ArrayList<Object>();
		var cte = ObjectEndpointScope.endpoints(requireDslContext(), plans, args);
		java.util.Collections.addAll(args, JSON.writeValueAsString(objects), actor.issuer(), actor.subject());
		var instances = requireDslContext().fetch("with " + cte + """
				select i.id,i.type_id from endpoints i join ont_object_type t on i.type_id=t.id
				where i.id in (select value::uuid from jsonb_array_elements_text(?::jsonb))
				and i.deleted_at is null and t.issuer=? and t.subject=? and t.deleted_at is null
				and t.definition->>'visibility'<>'HIDDEN'
				""", args.toArray()).intoMap(0);
		if (!instances.containsKey(start))
			return Set.of();
		var startType = instances.get(start).get(1, String.class);
		var definitions = linkTypes(actor, links);
		var accessible = new HashSet<String>();
		for (var view : views) {
			var query = view.query();
			var path = query.linkTypeIds().stream().map(this::parseUuid).toList();
			var types = typeChain(startType, path, query.reverse(), definitions);
			if (types.isEmpty())
				continue;
			if (!query.targetId().isEmpty()) {
				var target = instances.get(parseUuid(query.targetId()));
				if (target == null || !types.getLast().equals(target.get(1, String.class)))
					continue;
			}
			accessible.add(view.id());
		}
		return accessible;
	}

	private Map<?, Record> linkTypes(AuthenticatedIdentity actor, Collection<UUID> links) {
		return requireDslContext()
			.fetch("""
					select l.id,l.source_type_id,l.target_type_id
					from ont_link_type l join ont_object_type a on l.source_type_id=a.id
					join ont_object_type b on l.target_type_id=b.id
					where l.issuer=? and l.subject=? and l.deleted_at is null
					and l.id in (select value::uuid from jsonb_array_elements_text(?::jsonb))
					and a.issuer=l.issuer and a.subject=l.subject and a.deleted_at is null and a.definition->>'visibility'<>'HIDDEN'
					and b.issuer=l.issuer and b.subject=l.subject and b.deleted_at is null and b.definition->>'visibility'<>'HIDDEN'
					""",
					actor.issuer(), actor.subject(), JSON.writeValueAsString(links))
			.intoMap(0);
	}

	private List<String> typeChain(String startType, List<UUID> links, List<Boolean> directions,
			Map<?, Record> definitions) {
		var types = new ArrayList<String>();
		types.add(startType);
		for (int i = 0; i < links.size(); i++) {
			var link = definitions.get(links.get(i));
			boolean reverse = directions.get(i);
			if (link == null || !types.getLast().equals(link.get(reverse ? 2 : 1, String.class)))
				return List.of();
			types.add(link.get(reverse ? 1 : 2, String.class));
		}
		return types;
	}

	/**
	 * 保存视图不能记录无权访问的对象标识，终点不要求当前恰好有边可达。
	 * @param traversal 同一快照中已授权的类型链
	 * @param plans 当前对象行策略
	 * @param targetId 视图中指定的终点
	 */
	public void requireTarget(GraphTraversalDTO traversal, String targetId, Map<String, ObjectSecurityPlanDTO> plans) {
		var args = new ArrayList<Object>();
		var cte = ObjectEndpointScope.endpoints(requireDslContext(), plans, args);
		args.add(parseUuid(targetId));
		args.add(parseUuid(traversal.types().getLast()));
		if (requireDslContext().fetchOne(
				"with " + cte + "select id from endpoints where id=? and type_id=? and deleted_at is null",
				args.toArray()) == null)
			throw missing();
	}

	/**
	 * @param actor 当前负责人
	 * @param traversal 已授权的类型链
	 * @param plans 当前对象行策略
	 * @param candidates 传入图中候选边列表，null 表示直接执行 PG 计划
	 * @return 已批量读取展示属性的候选路径
	 */
	public List<GraphPathDTO> paths(AuthenticatedIdentity actor, GraphTraversalDTO traversal,
			List<List<String>> candidates, Map<String, ObjectSecurityPlanDTO> plans) {
		var reverse = traversal.reverse();
		var links = traversal.links();
		var types = traversal.types().stream().map(this::parseUuid).toList();
		long at = traversal.at();
		var time = java.time.Instant.ofEpochSecond(Math.floorDiv(at, 1000000), Math.floorMod(at, 1000000) * 1000L)
			.atOffset(java.time.ZoneOffset.UTC);
		var fields = new StringBuilder();
		var joins = new StringBuilder();
		List<Object> arguments = new ArrayList<>();
		var cte = ObjectEndpointScope.endpoints(requireDslContext(), plans, arguments);
		arguments.add(actor.issuer());
		arguments.add(actor.subject());
		arguments.add(time);
		arguments.add(candidates == null ? null : JSON.writeValueAsString(candidates));
		arguments.add(traversal.start());
		arguments.add(types.getFirst());
		for (int i = 0; i < links.size(); i++) {
			boolean backwards = reverse.get(i);
			fields.append(STEP_FIELDS.formatted(i + 1));
			String fromColumn = backwards ? "target_id" : "source_id";
			String toColumn = backwards ? "source_id" : "target_id";
			String stepJoin = STEP_JOINS.formatted(i + 1, i, fromColumn, toColumn);
			joins.append(stepJoin);
			// 与 Neo4j 保持一致，允许重访节点，但同一条边不能在路径中出现两次。
			for (int previous = 1; previous <= i; previous++)
				joins.append(" and e").append(i + 1).append(".id<>e").append(previous).append(".id\n");
			arguments.add(links.get(i));
			arguments.add(types.get(i + 1));
		}
		arguments.add(this.graphProperties.maxPaths() + 1);
		return requireDslContext()
			.resultQuery("with " + cte + ", " + PATHS.formatted(fields, joins), arguments.toArray())
			.queryTimeout(graphProperties.timeoutSeconds())
			.fetch()
			.map(this::path);
	}

	/**
	 * @param row 起点三列，随后每一步包含边标识及下一节点三列
	 * @return 已核验的业务路径
	 */
	private GraphPathDTO path(Record row) {
		var nodes = new ArrayList<GraphNodeDTO>();
		var edges = new ArrayList<String>();
		for (int i = 0; i < row.size(); i += 4) {
			if (i > 0)
				edges.add(row.get(i - 1, String.class));
			nodes.add(new GraphNodeDTO(row.get(i, String.class), row.get(i + 1, String.class),
					row.get(i + 2, String.class)));
		}
		return new GraphPathDTO(nodes, edges);
	}

	/**
	 * @return 不区分无权、失效及起点或关系不存在
	 */
	private BusinessException missing() {
		return new BusinessException(404, "GRAPH_PATH_MISSING", "无法访问指定起点或关联路径");
	}

}
