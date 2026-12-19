package io.ontoaxis.pipeline.repository.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 只读取本域中当前用户的资源标识、版本及直接引用，排除业务行、查询文本和连接信息。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqPipelineLineageRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	/**
	 * @param context 事务中的数据库上下文
	 */
	public JooqPipelineLineageRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "LINEAGE_UNAVAILABLE", "暂时无法读取血缘"));
	}

	/**
	 * @param actor 当前访问者
	 * @param limit 读取上限
	 * @param tables 是否有权引用原始表
	 * @param models 是否可见模型清单
	 * @return 本域直接依赖
	 */
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, int limit, boolean tables, boolean models) {
		// 发布后以发布图为准，草稿中尚未部署的输入不影响已发布数据集。
		return requireDslContext().fetch("""
				select f.id,coalesce(r.name,f.name) as name,coalesce(r.release_no,f.version) as version,
				       case when r.release_no is null then 'DRAFT' else 'PUBLISHED' end as status,
				       array(select distinct n->>'tableId' from jsonb_array_elements(coalesce(r.nodes,f.nodes)) n
				             where coalesce(n->>'tableId','')<>'' order by 1) as tables,
				       (select jsonb_agg(distinct jsonb_build_object('id',n->'llm'->>'providerId',
				            'model',n->'llm'->>'model','version',n->'llm'->>'version'))::text
				          from jsonb_array_elements(coalesce(r.nodes,f.nodes)) n
				          where ? and n->>'kind'='USE_LLM' and n->'llm'->>'providerId'<>'') as models
				from ont_pipeline_flow f left join ont_pipeline_release r
				    on r.flow_id=f.id and r.release_no=f.published_version
				where f.issuer=? and f.subject=? and not f.deleted order by f.update_time desc,f.id limit ?
				""", models, actor.issuer(), actor.subject(), limit).map(row -> {
			List<LineageInputDTO> inputs = new ArrayList<>();
			if (tables)
				for (String id : row.get("tables", String[].class))
					inputs.add(new LineageInputDTO("TABLE", id, 0, "原始表输入"));
			if (row.get("models") != null)
				for (JsonNode model : JSON.readTree(row.get("models", String.class))) {
					String id = model.path("id").asString() + "/" + model.path("model").asString();
					inputs.add(new LineageInputDTO("MODEL", id, model.path("version").asLong(), "模型转换"));
				}
			return new LineageNodeDTO("PIPELINE", row.get("id", String.class), row.get("name", String.class),
					row.get("version", Long.class), row.get("status", String.class), inputs);
		});
	}

}
