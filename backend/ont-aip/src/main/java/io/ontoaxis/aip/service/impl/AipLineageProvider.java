package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.aip.repository.impl.JooqAipLineageRepository;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.ExecutionResourceProvider;
import io.ontoaxis.core.service.LineageProvider;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 当前用户可见的 AI 函数、助手和关联评估集。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AipLineageProvider implements LineageProvider, ExecutionResourceProvider {

	private static final SafeLogger LOG = SafeLogger.getLogger(AipLineageProvider.class);

	private final JooqAipLineageRepository repository;

	/**
	 * @param repository 本域的授权血缘查询
	 */
	public AipLineageProvider(JooqAipLineageRepository repository) {
		this.repository = repository;
	}

	@Override
	@Transactional(readOnly = true)
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		if (limit <= 0 || !permissions.contains("aip:logic:read") && !permissions.contains("aip:agent:read")
				&& !permissions.contains("system:llm-provider:read")
				&& !permissions.contains("system:llm-provider:execute"))
			return List.of();
		List<LineageNodeDTO> nodes = this.repository.findNodes(actor, permissions, limit);
		LOG.debug("汇总 AI 资源和评估集血缘 nodes={} limit={}", nodes.size(), limit);
		return nodes;
	}

	@Override
	public Map<String, String> visibleExecutionNames(AuthenticatedIdentity actor, Set<String> permissions, String kind,
			List<String> ids) {
		if (ids.isEmpty())
			return Map.of();
		return switch (kind) {
			case "AGENT" -> permissions.contains("aip:agent:read") ? this.repository.agentNames(actor, ids) : Map.of();
			case "AI_LOGIC" ->
				permissions.contains("aip:logic:read") ? this.repository.logicNames(actor, ids) : Map.of();
			default -> Map.of();
		};
	}

}
