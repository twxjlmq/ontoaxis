package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.GraphCheckpointDTO;
import io.ontoaxis.object.dto.GraphProjectionDTO;
import io.ontoaxis.object.integration.Neo4jProjectionClient;
import io.ontoaxis.object.repository.impl.JooqGraphProjectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在提交后的 PG 事件和独立图库之间投递。只在 PG 事务外访问图库，重试沿用原事件位置和业务时间。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class GraphProjectionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(GraphProjectionService.class);

	private final GraphProperties graphProperties;

	private final JooqGraphProjectionRepository jooqGraphProjectionRepository;

	private final Neo4jProjectionClient neo4jProjectionClient;

	/**
	 * @param graphProperties 图配置
	 * @param jooqGraphProjectionRepository 进度与事件
	 * @param neo4jProjectionClient 图读写
	 */
	public GraphProjectionService(GraphProperties graphProperties,
			JooqGraphProjectionRepository jooqGraphProjectionRepository, Neo4jProjectionClient neo4jProjectionClient) {
		this.graphProperties = graphProperties;
		this.jooqGraphProjectionRepository = jooqGraphProjectionRepository;
		this.neo4jProjectionClient = neo4jProjectionClient;
	}

	/**
	 * @param actor 当前负责人
	 * @return 启用情况、健康状态与投影进度
	 */
	public GraphProjectionDTO status(AuthenticatedIdentity actor) {
		if (!graphProperties.enabled())
			return new GraphProjectionDTO(false, "DISABLED", 0, null);
		var checkpoint = jooqGraphProjectionRepository.checkpoint(actor);
		if (checkpoint != null && checkpoint.attempts() >= 8)
			return view(checkpoint, "FAILED");
		try {
			if (!neo4jProjectionClient.available(checkpoint))
				return view(checkpoint, "UNAVAILABLE");
		}
		catch (RuntimeException failure) {
			LOG.warn("图投影健康检查失败", failure);
			return view(checkpoint, "UNAVAILABLE");
		}
		if (checkpoint == null || (checkpoint.current() && checkpoint.building() == null))
			return view(checkpoint, "READY");
		return view(checkpoint, checkpoint.building() != null ? "BUILDING" : "LAGGING");
	}

	/**
	 * @param actor 已授权的类型负责人
	 * @return 新的隔离重建进度
	 */
	@Transactional
	public GraphProjectionDTO rebuild(AuthenticatedIdentity actor) {
		if (!graphProperties.enabled())
			throw new BusinessException(409, "GRAPH_DISABLED", "未启用图投影");
		var checkpoint = jooqGraphProjectionRepository.rebuild(actor);
		LOG.info("已请求重建图投影 scope={} head={}", checkpoint.id(), checkpoint.head());
		return view(checkpoint, "BUILDING");
	}

	/**
	 * 领取、图写入与确认各自提交，图失败不回滚业务事实。
	 */
	public void projectNextBatch() {
		if (!graphProperties.enabled())
			return;
		jooqGraphProjectionRepository.claim().ifPresent(checkpoint -> {
			try {
				if (checkpoint.retired() != null) {
					jooqGraphProjectionRepository.cleaned(checkpoint,
							neo4jProjectionClient.retire(checkpoint.retired()));
					return;
				}
				var events = jooqGraphProjectionRepository.events(checkpoint, graphProperties.batchSize());
				long end = neo4jProjectionClient.apply(checkpoint, events);
				if (!jooqGraphProjectionRepository.confirm(checkpoint, end))
					LOG.warn("图投影租约已变化 scope={} position={}", checkpoint.id(), end);
				else
					LOG.debug("图投影批次完成 scope={} position={} head={}", checkpoint.id(), end, checkpoint.head());
			}
			catch (RuntimeException failure) {
				jooqGraphProjectionRepository.fail(checkpoint);
				if (checkpoint.attempts() >= 7)
					LOG.error("图投影重复失败，暂停投递等待重建 scope={}", checkpoint.id(), failure);
				else
					LOG.warn("图投影将重试 scope={} position={} attempts={}", checkpoint.id(), checkpoint.cursor(),
							checkpoint.attempts() + 1, failure);
			}
		});
	}

	/**
	 * @param checkpoint 进度，尚无事件时为空
	 * @param status 可对外展示的状态
	 * @return 不暴露身份、连接和内部代号的状态
	 */
	private GraphProjectionDTO view(GraphCheckpointDTO checkpoint, String status) {
		return checkpoint == null ? new GraphProjectionDTO(true, status, 0, null) : new GraphProjectionDTO(true, status,
				checkpoint.head() - checkpoint.cursor(), checkpoint.confirmedAt());
	}

}
