package io.ontoaxis.dataset.repository.impl;

import java.util.Optional;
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

}
