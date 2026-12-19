package io.ontoaxis.dataset.repository.impl;

import java.util.List;
import java.util.Optional;
import io.ontoaxis.core.dto.DatasetQualityEventDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.DatasetPublicationReader;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * 从数据集清单读取最后一次发布水位，不读取逻辑数据行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqDatasetPublicationReader extends AbstractJooqRepository implements DatasetPublicationReader {

	/**
	 * @param context 数据集数据库
	 */
	public JooqDatasetPublicationReader(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "DATASET_UNAVAILABLE", "数据集暂不可用"));
	}

	@Override
	public long latest(AuthenticatedIdentity actor, String id) {
		Long latest = this.requireDslContext()
			.fetchOptional("""
					select latest_version from ont_dataset_manifest
					where id=? and issuer=? and subject=? and not deleted
					""", this.parseUuid(id), actor.issuer(), actor.subject())
			.map(row -> row.get(0, Long.class))
			.orElse(null);
		if (latest == null || latest < 1)
			throw new BusinessException(404, "DATASET_MISSING", "请选择可访问的已发布数据集");
		return latest;
	}

	@Override
	public long qualityHead(AuthenticatedIdentity actor, String id) {
		return requireDslContext().fetchOptional("""
				select coalesce((select max(r.quality_position) from ont_dataset_run r where r.manifest_id=m.id),0)
				from ont_dataset_manifest m where m.id=? and m.issuer=? and m.subject=? and not m.deleted
				""", parseUuid(id), actor.issuer(), actor.subject())
			.map(row -> row.get(0, Long.class))
			.orElseThrow(() -> new BusinessException(404, "DATASET_MISSING", "请选择可访问的已发布数据集"));
	}

	@Override
	public List<DatasetQualityEventDTO> qualityEvents(AuthenticatedIdentity actor, String id, long after, long through,
			int limit) {
		if (after < 0 || through < after || limit < 1)
			throw new BusinessException(422, "INVALID_QUALITY_RANGE", "质量事件读取范围无效");
		var events = requireDslContext()
			.fetch("""
					select r.quality_position,r.id,r.revision,r.quality_status,r.row_count
					from ont_dataset_manifest m join ont_dataset_run r on r.manifest_id=m.id
					where m.id=? and m.issuer=? and m.subject=? and not m.deleted and r.quality_position>? and r.quality_position<=?
					order by r.quality_position limit ?
					""",
					parseUuid(id), actor.issuer(), actor.subject(), after, through, limit)
			.map(row -> new DatasetQualityEventDTO(row.get(0, Long.class), row.get(1, String.class),
					row.get(2, Long.class), row.get(3, String.class), row.get(4, Long.class)));
		if (events.isEmpty())
			latest(actor, id);
		return events;
	}

}
