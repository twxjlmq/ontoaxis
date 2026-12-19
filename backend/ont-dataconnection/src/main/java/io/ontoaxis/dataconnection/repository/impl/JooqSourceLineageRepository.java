package io.ontoaxis.dataconnection.repository.impl;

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
public class JooqSourceLineageRepository extends AbstractJooqRepository {

	/**
	 * @param context 事务中的数据库上下文
	 */
	public JooqSourceLineageRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "LINEAGE_UNAVAILABLE", "暂时无法读取血缘"));
	}

	/**
	 * @param actor 当前访问者
	 * @param limit 读取上限
	 * @return 本域直接依赖
	 */
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, int limit) {
		return requireDslContext()
			.fetch("""
					with owned as (select id,name,version,enabled from ont_data_source where issuer=? and subject=?)
					select 'SOURCE' as kind,id,name,version,case when enabled then 'ACTIVE' else 'DISABLED' end as status,null as parent
					from owned
					union all
					select 'TABLE',r.id,concat_ws('.',nullif(r.schema_name,''),r.table_name),r.version,'ACTIVE',r.source_id
					from ont_raw_table r join owned s on s.id=r.source_id
					order by kind,name,id limit ?
					""",
					actor.issuer(), actor.subject(), limit)
			.map(row -> {
				String parent = row.get("parent", String.class);
				return new LineageNodeDTO(row.get("kind", String.class), row.get("id", String.class),
						row.get("name", String.class), row.get("version", Long.class), row.get("status", String.class),
						parent == null ? List.of() : List.of(new LineageInputDTO("SOURCE", parent, 0, "来源")));
			});
	}

}
