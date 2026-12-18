package io.ontoaxis.object.repository.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.GraphCheckpointDTO;
import io.ontoaxis.object.dto.GraphNodeDTO;
import io.ontoaxis.object.dto.GraphPathDTO;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphTraversalDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 三跳遍历先核对类型链与可见范围，再在 PG 中批量取回路径和当前可见标题。 混合计划使用图库候选边的主键联查，PG 独立计划使用端点查找，均采用同一时点与相同权限条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqGraphQueryRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String PATHS = """
			with allowed as (
			 select id,definition->>'titleProperty' as title_code from ont_object_type
			 where issuer=? and subject=? and deleted_at is null and definition->>'visibility'<>'HIDDEN'
			), settings as (
			 select ?::boolean r1,?::boolean r2,?::boolean r3,?::timestamptz at_time,
			   ?::uuid k1,?::uuid k2,?::uuid k3,?::uuid start_id,?::jsonb candidates
			)
			select a.id,a.type_id,coalesce(nullif(a.properties->>ta.title_code,''),a.business_key),
			b.id,b.type_id,coalesce(nullif(b.properties->>tb.title_code,''),b.business_key),
			c.id,c.type_id,coalesce(nullif(c.properties->>tc.title_code,''),c.business_key),
			d.id,d.type_id,coalesce(nullif(d.properties->>td.title_code,''),d.business_key),
			x.id,y.id,z.id
			from settings s
			join ont_object_instance a on a.id=s.start_id
			join allowed ta on ta.id=a.type_id
			left join lateral jsonb_array_elements(s.candidates) path on true
			join ont_link_instance x on x.type_id=s.k1 and (s.candidates is null or x.id=(path.value->>0)::uuid)
			 and a.id=case when s.r1 then x.target_id else x.source_id end
			join ont_object_instance b on b.id=case when s.r1 then x.source_id else x.target_id end
			join allowed tb on tb.id=b.type_id
			join ont_link_instance y on y.type_id=s.k2 and (s.candidates is null or y.id=(path.value->>1)::uuid)
			 and b.id=case when s.r2 then y.target_id else y.source_id end
			join ont_object_instance c on c.id=case when s.r2 then y.source_id else y.target_id end
			join allowed tc on tc.id=c.type_id
			join ont_link_instance z on z.type_id=s.k3 and (s.candidates is null or z.id=(path.value->>2)::uuid)
			 and c.id=case when s.r3 then z.target_id else z.source_id end
			join ont_object_instance d on d.id=case when s.r3 then z.source_id else z.target_id end
			join allowed td on td.id=d.type_id
			where a.deleted_at is null and b.deleted_at is null and c.deleted_at is null and d.deleted_at is null
			and x.id<>y.id and y.id<>z.id and x.id<>z.id
			and x.valid_from<=s.at_time and (x.valid_to is null or s.at_time<x.valid_to)
			and y.valid_from<=s.at_time and (y.valid_to is null or s.at_time<y.valid_to)
			and z.valid_from<=s.at_time and (z.valid_to is null or s.at_time<z.valid_to)
			and a.type_id=? and b.type_id=? and c.type_id=? and d.type_id=?
			limit ?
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
	 * @param query 三跳类型与方向
	 * @param checkpoint 同一快照中的投影状态
	 * @param at 第一次查询用数据库时间，二次验证沿用该时点
	 * @return 端点与关系类型全部通过范围检查的遍历
	 */
	public GraphTraversalDTO validate(AuthenticatedIdentity actor, GraphQueryDTO query, GraphCheckpointDTO checkpoint,
			Long at) {
		var db = requireDslContext();
		UUID start = parseUuid(query.startId());
		var links = query.linkTypeIds().stream().map(this::parseUuid).toList();
		var row = db.fetchOne(
				"""
						select i.type_id,(extract(epoch from statement_timestamp())*1000000)::bigint
						from ont_object_instance i join ont_object_type t on i.type_id=t.id
						where i.id=? and i.deleted_at is null and t.issuer=? and t.subject=? and t.deleted_at is null and t.definition->>'visibility'<>'HIDDEN'
						""",
				start, actor.issuer(), actor.subject());
		if (row == null)
			throw missing();
		var types = new ArrayList<String>();
		types.add(row.get(0, String.class));
		var definitions = db
			.fetch("""
					select l.id,l.source_type_id,l.target_type_id
					from ont_link_type l join ont_object_type a on l.source_type_id=a.id
					join ont_object_type b on l.target_type_id=b.id
					where l.issuer=? and l.subject=? and l.id in (?,?,?) and l.deleted_at is null
					and a.issuer=l.issuer and a.subject=l.subject and a.deleted_at is null and a.definition->>'visibility'<>'HIDDEN'
					and b.issuer=l.issuer and b.subject=l.subject and b.deleted_at is null and b.definition->>'visibility'<>'HIDDEN'
					""",
					actor.issuer(), actor.subject(), links.get(0), links.get(1), links.get(2))
			.intoMap(0);
		for (int i = 0; i < 3; i++) {
			var link = definitions.get(links.get(i));
			boolean reverse = query.reverse().get(i);
			if (link == null || !types.getLast().equals(link.get(reverse ? 2 : 1, String.class)))
				throw missing();
			types.add(link.get(reverse ? 1 : 2, String.class));
		}
		return new GraphTraversalDTO(start, links, types, query.reverse(), at == null ? row.get(1, Long.class) : at,
				checkpoint);
	}

	/**
	 * @param actor 当前负责人
	 * @param traversal 已授权的类型链
	 * @param candidates 传入图中候选边列表，null 表示直接执行 PG 计划
	 * @return 已批量读取展示属性的候选路径
	 */
	public List<GraphPathDTO> paths(AuthenticatedIdentity actor, GraphTraversalDTO traversal,
			List<List<String>> candidates) {
		var reverse = traversal.reverse();
		var links = traversal.links();
		var types = traversal.types().stream().map(this::parseUuid).toList();
		long at = traversal.at();
		var time = java.time.Instant.ofEpochSecond(Math.floorDiv(at, 1000000), Math.floorMod(at, 1000000) * 1000L)
			.atOffset(java.time.ZoneOffset.UTC);
		return requireDslContext()
			.resultQuery(PATHS, actor.issuer(), actor.subject(), reverse.get(0), reverse.get(1), reverse.get(2), time,
					links.get(0), links.get(1), links.get(2), traversal.start(),
					candidates == null ? null : JSON.writeValueAsString(candidates), types.get(0), types.get(1),
					types.get(2), types.get(3), graphProperties.maxPaths() + 1)
			.queryTimeout(graphProperties.timeoutSeconds())
			.fetch()
			.map(this::path);
	}

	/**
	 * @param row 已限定的四个节点与三条边
	 * @return 业务路径
	 */
	private GraphPathDTO path(Record row) {
		var nodes = new ArrayList<GraphNodeDTO>();
		for (int i = 0; i < 12; i += 3)
			nodes.add(new GraphNodeDTO(row.get(i, String.class), row.get(i + 1, String.class),
					row.get(i + 2, String.class)));
		return new GraphPathDTO(nodes,
				List.of(row.get(12, String.class), row.get(13, String.class), row.get(14, String.class)));
	}

	/**
	 * @return 不区分无权、失效及起点或关系不存在
	 */
	private BusinessException missing() {
		return new BusinessException(404, "GRAPH_PATH_MISSING", "无法访问指定起点或关联路径");
	}

}
