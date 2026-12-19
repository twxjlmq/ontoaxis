package io.ontoaxis.dataset.repository.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;

import org.springframework.stereotype.Repository;

/**
 * 只读取本域中当前用户的资源标识、版本及直接引用，排除业务行、查询文本和连接信息。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqDatasetLineageRepository extends AbstractJooqRepository {

	/**
	 * @param context 事务中的数据库上下文
	 */
	public JooqDatasetLineageRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "LINEAGE_UNAVAILABLE", "暂时无法读取血缘"));
	}

	/**
	 * @param actor 当前访问者
	 * @param limit 读取上限
	 * @param tables 是否有权引用原始表
	 * @param flows 是否有权引用管道
	 * @return 本域直接依赖
	 */
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, int limit, boolean tables, boolean flows) {
		return requireDslContext()
			.fetch("""
					select m.id,m.name,m.current_version,d.definition#>>'{plan,flowId}' as flow_id,
					       (d.definition#>>'{plan,release}')::bigint as release,
					                   array(select distinct i->>'tableId' from jsonb_array_elements(d.definition#>'{plan,inputs}') i
					                        where coalesce(i->>'tableId','')<>'' order by 1) as tables
					from ont_dataset_manifest m join ont_dataset_definition d
					    on d.manifest_id=m.id and d.revision=m.current_version
					where m.issuer=? and m.subject=? and not m.deleted order by m.update_time desc,m.id limit ?
					""",
					actor.issuer(), actor.subject(), limit)
			.map(row -> {
				String flow = row.get("flow_id", String.class);
				Long release = row.get("release", Long.class);
				var inputs = new ArrayList<LineageInputDTO>();
				if (flows && flow != null && release != null)
					inputs.add(new LineageInputDTO("PIPELINE", flow, release, "输出"));
				if (tables)
					for (String id : row.get("tables", String[].class))
						inputs.add(new LineageInputDTO("TABLE", id, 0, "发布输入"));
				return new LineageNodeDTO("DATASET", row.get("id", String.class), row.get("name", String.class),
						row.get("current_version", Long.class), "PUBLISHED", inputs);
			});
	}

}
