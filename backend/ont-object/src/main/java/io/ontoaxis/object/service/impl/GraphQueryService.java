package io.ontoaxis.object.service.impl;

import java.util.List;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphResultDTO;
import io.ontoaxis.object.integration.Neo4jProjectionClient;
import org.springframework.stereotype.Service;

/**
 * 一至二跳采用 PostgreSQL，三跳按投影进度选择遍历计划，图不可用时由 PostgreSQL 完成等价查询。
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
	 * 保存或打开查询视图时检查可访问的起点与类型链，不执行实例遍历。
	 * @param actor 登录负责人
	 * @param query 待保存或恢复的查询
	 */
	public void validate(AuthenticatedIdentity actor, GraphQueryDTO query) {
		checkQuery(query);
		this.graphSnapshotService.validate(actor, query);
	}

	/**
	 * @param actor 登录负责人
	 * @param query 逐跳关联类型和方向、终点条件及分页
	 * @return 相同范围内的终点分页
	 */
	public GraphResultDTO query(AuthenticatedIdentity actor, GraphQueryDTO query) {
		checkQuery(query);
		if (query.linkTypeIds().size() < 3 || !this.graphProperties.enabled())
			return this.graphSnapshotService.read(actor, query, null, null);
		var before = graphSnapshotService.prepare(actor, query);
		List<List<String>> candidates = null;
		if (before.checkpoint() != null && before.checkpoint().current()) {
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

	private static void checkQuery(GraphQueryDTO query) {
		PageRequest.validateSearch(query.search(), query.page(), query.pageSize());
		int hops = query.linkTypeIds().size();
		if (hops < 1 || hops > 3 || query.reverse().size() != hops
				|| query.reverse().stream().anyMatch(java.util.Objects::isNull))
			throw new BusinessException(422, "INVALID_GRAPH_PATH", "请指定一至三个关联类型，并为每一跳选择方向");
		if (query.search().indexOf(0) >= 0)
			throw new BusinessException(422, "INVALID_GRAPH_SEARCH", "终点标题关键词包含无效字符");
		if (!query.targetId().isEmpty())
			UuidIdentifier.parse(query.targetId());
	}

}
