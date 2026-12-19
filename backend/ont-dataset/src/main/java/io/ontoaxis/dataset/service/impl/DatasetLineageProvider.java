package io.ontoaxis.dataset.service.impl;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.LineageProvider;
import io.ontoaxis.dataset.repository.impl.JooqDatasetLineageRepository;

import org.springframework.stereotype.Service;

/**
 * 沿用业务目录的访问权限，按当前请求主体读取依赖。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DatasetLineageProvider implements LineageProvider {

	private final JooqDatasetLineageRepository jooqDatasetLineageRepository;

	/**
	 * @param jooqDatasetLineageRepository 领域依赖查询
	 */
	public DatasetLineageProvider(JooqDatasetLineageRepository jooqDatasetLineageRepository) {
		this.jooqDatasetLineageRepository = jooqDatasetLineageRepository;
	}

	@Override
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		return permissions.contains("dataset:definition:read") ? this.jooqDatasetLineageRepository.nodes(actor, limit,
				permissions.contains("dataconnection:data-source:read"), permissions.contains("pipeline:flow:read"))
				: List.of();
	}

}
