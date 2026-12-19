package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.Set;
import io.ontoaxis.aip.dto.ExecutionPageDTO;
import io.ontoaxis.aip.dto.ExecutionLogsDTO;
import io.ontoaxis.aip.dto.ExecutionTraceDTO;
import io.ontoaxis.aip.dto.ExecutionFilterDTO;
import io.ontoaxis.aip.dto.ExecutionResourceDTO;
import io.ontoaxis.aip.repository.impl.JooqExecutionRepository;
import io.ontoaxis.aip.repository.impl.JooqExecutionScopeRepository;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.service.ExecutionResourceProvider;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在同一数据库快照内核对执行人和各模块当前仍可见的资源。按授权范围重新计算链路摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ExecutionHistoryService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ExecutionHistoryService.class);

	private static final Set<String> KINDS = Set.of("WORKSHOP", "FUNCTION", "ACTION", "AUTOMATION", "AGENT", "AI_LOGIC",
			"MODEL");

	private final List<ExecutionResourceProvider> providers;

	private final JooqExecutionScopeRepository jooqExecutionScopeRepository;

	private final JooqExecutionRepository repository;

	/**
	 * @param providers 各模块的资源可见范围
	 * @param jooqExecutionScopeRepository 输出实际涉及的资源标识
	 * @param repository 调用链仓储
	 */
	public ExecutionHistoryService(List<ExecutionResourceProvider> providers,
			JooqExecutionScopeRepository jooqExecutionScopeRepository, JooqExecutionRepository repository) {
		this.jooqExecutionScopeRepository = jooqExecutionScopeRepository;
		this.providers = List.copyOf(providers);
		this.repository = repository;
	}

	/**
	 * @param grant 入口有效权限
	 * @param filter 查询条件
	 * @return 运行摘要
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ExecutionPageDTO list(EffectiveAuthorizationDTO grant, ExecutionFilterDTO filter) {
		validate(filter);
		List<ExecutionResourceDTO> resources = scope(grant,
				() -> this.jooqExecutionScopeRepository.recent(grant.identity(), filter.days()));
		var result = repository.chains(grant.identity(), resources, filter);
		LOG.debug("查询调用链 days={} page={} total={}", filter.days(), filter.page(), result.total());
		return result;
	}

	/**
	 * @param grant 入口有效权限
	 * @param traceId 追踪标识
	 * @return 授权时间线
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ExecutionTraceDTO trace(EffectiveAuthorizationDTO grant, String traceId) {
		var id = UuidIdentifier.normalize(traceId);
		List<ExecutionResourceDTO> resources = scope(grant,
				() -> this.jooqExecutionScopeRepository.trace(grant.identity(), id));
		return repository.trace(grant.identity(), resources, id, "", "", "");
	}

	/**
	 * @param grant 入口有效权限
	 * @param kind 请求类型
	 * @param resourceId 来源资源
	 * @param requestId 原始请求
	 * @return 关联时间线
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ExecutionTraceDTO lookup(EffectiveAuthorizationDTO grant, String kind, String resourceId, String requestId) {
		String id = UuidIdentifier.normalize(resourceId);
		String request = UuidIdentifier.normalize(requestId);
		List<ExecutionResourceDTO> resources = scope(grant,
				() -> this.jooqExecutionScopeRepository.lookup(grant.identity(), kind, id, request));
		if (!Set.of("AGENT", "AI_LOGIC").contains(kind)
				|| resources.stream().noneMatch(r -> r.kind().equals(kind) && r.id().equals(id)))
			throw new BusinessException(404, "TRACE_NOT_FOUND", "未找到可见的调用链");
		return repository.trace(grant.identity(), resources, null, kind, id, request);
	}

	/**
	 * @param grant 当前授权
	 * @param filter 作用于全部统计的筛选
	 * @param level 明细等级
	 * @return 执行事件及模型、错误统计
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ExecutionLogsDTO logs(EffectiveAuthorizationDTO grant, ExecutionFilterDTO filter, String level) {
		validate(filter);
		if (!Set.of("", "ERROR", "INFO").contains(level))
			throw new BusinessException(422, "TRACE_LOG_LEVEL", "日志级别无效");
		var resources = scope(grant, () -> this.jooqExecutionScopeRepository.recent(grant.identity(), filter.days()));
		var result = repository.logs(grant.identity(), resources, filter, level);
		LOG.debug("查询服务日志 days={} level={} total={}", filter.days(), level, result.total());
		return result;
	}

	private void validate(ExecutionFilterDTO filter) {
		PageRequest.validateSearch(filter.keyword(), filter.page(), filter.pageSize());
		if (!filter.kind().isEmpty() && !KINDS.contains(filter.kind())
				|| !Set.of("", "RUNNING", "FAILED", "SUCCEEDED").contains(filter.status()) || filter.days() < 1
				|| filter.days() > 30 || filter.keyword().indexOf(0) >= 0) {
			LOG.warn("调用链查询范围无效 days={}", filter.days());
			throw new BusinessException(422, "TRACE_QUERY", "请检查调用类型、状态和查询天数");
		}
	}

	/** 在筛选和分页前核准全部候选，不受画布节点数量和资源更新时间限制。 */
	private List<ExecutionResourceDTO> scope(EffectiveAuthorizationDTO grant,
			Supplier<Map<String, List<String>>> candidates) {
		if (!grant.permissions().contains("aip:observability:read"))
			throw new BusinessException(403, "AIP_OBSERVABILITY_DENIED", "没有执行历史查看权限");
		List<ExecutionResourceDTO> resources = new ArrayList<>();
		candidates.get().forEach((kind, ids) -> {
			for (ExecutionResourceProvider provider : this.providers) {
				provider.visibleExecutionNames(grant.identity(), grant.permissions(), kind, ids)
					.forEach((id, name) -> resources.add(new ExecutionResourceDTO(kind, id, name)));
			}
		});
		return List.copyOf(resources);
	}

}
