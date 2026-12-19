package io.ontoaxis.pipeline.service.impl;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.LineageProvider;
import io.ontoaxis.pipeline.repository.impl.JooqPipelineLineageRepository;

import org.springframework.stereotype.Service;

/**
 * 沿用业务目录的访问权限，按当前请求主体读取依赖。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class PipelineLineageProvider implements LineageProvider {

	private final JooqPipelineLineageRepository jooqPipelineLineageRepository;

	/**
	 * @param jooqPipelineLineageRepository 领域依赖查询
	 */
	public PipelineLineageProvider(JooqPipelineLineageRepository jooqPipelineLineageRepository) {
		this.jooqPipelineLineageRepository = jooqPipelineLineageRepository;
	}

	@Override
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		return permissions.contains("pipeline:flow:read") ? this.jooqPipelineLineageRepository.nodes(actor, limit,
				permissions.contains("dataconnection:data-source:read"),
				permissions.contains("system:llm-provider:read") || permissions.contains("system:llm-provider:execute"))
				: List.of();
	}

}
