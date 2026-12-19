package io.ontoaxis.dataconnection.service.impl;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.LineageProvider;
import io.ontoaxis.dataconnection.repository.impl.JooqSourceLineageRepository;

import org.springframework.stereotype.Service;

/**
 * 沿用业务目录的访问权限，按当前请求主体读取依赖。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SourceLineageProvider implements LineageProvider {

	private final JooqSourceLineageRepository jooqSourceLineageRepository;

	/**
	 * @param jooqSourceLineageRepository 领域依赖查询
	 */
	public SourceLineageProvider(JooqSourceLineageRepository jooqSourceLineageRepository) {
		this.jooqSourceLineageRepository = jooqSourceLineageRepository;
	}

	@Override
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		return permissions.contains("dataconnection:data-source:read")
				? this.jooqSourceLineageRepository.nodes(actor, limit) : List.of();
	}

}
