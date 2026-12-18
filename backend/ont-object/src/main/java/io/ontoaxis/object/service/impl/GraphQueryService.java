package io.ontoaxis.object.service.impl;

import java.util.List;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphResultDTO;
import io.ontoaxis.object.integration.Neo4jProjectionClient;
import org.springframework.stereotype.Service;

/**
 * 按投影进度选择三跳遍历计划，图不可用时由 PostgreSQL 完成等价查询。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class GraphQueryService {

	private static final SafeLogger LOG = SafeLogger.getLogger(GraphQueryService.class);

	private final GraphProperties graphProperties;

	private final GraphSnapshotService graphSnapshotService;

	private final Neo4jProjectionClient neo4jProjectionClient;

	/**
	 * @param graphProperties 图功能开关及资源限制
	 * @param graphSnapshotService 可信查询快照
	 * @param neo4jProjectionClient 有界图库候选查询
	 */
	public GraphQueryService(GraphProperties graphProperties, GraphSnapshotService graphSnapshotService,
			Neo4jProjectionClient neo4jProjectionClient) {
		this.graphProperties = graphProperties;
		this.graphSnapshotService = graphSnapshotService;
		this.neo4jProjectionClient = neo4jProjectionClient;
	}

	/**
	 * @param actor 登录负责人
	 * @param query 三个关联类型及方向
	 * @return 相同范围内的终点分页
	 */
	public GraphResultDTO query(AuthenticatedIdentity actor, GraphQueryDTO query) {
		PageRequest.validateSearch("", query.page(), query.pageSize());
		if (query.linkTypeIds().size() != 3 || query.reverse().size() != 3
				|| query.reverse().stream().anyMatch(java.util.Objects::isNull))
			throw new BusinessException(422, "INVALID_GRAPH_PATH", "请指定三个关联类型及方向");
		var before = graphSnapshotService.prepare(actor, query);
		List<List<String>> candidates = null;
		if (graphProperties.enabled() && before.checkpoint() != null && before.checkpoint().current()) {
			try {
				candidates = neo4jProjectionClient.paths(before);
			}
			catch (RuntimeException failure) {
				LOG.warn("图库查询失败，切换至 PG 计划 scope={}", before.checkpoint().id(), failure);
			}
			if (candidates != null && candidates.size() > graphProperties.maxPaths())
				throw new BusinessException(422, "GRAPH_LIMIT", "候选路径超过上限，请缩小关联范围");
		}
		return graphSnapshotService.read(actor, query, before, candidates);
	}

}
