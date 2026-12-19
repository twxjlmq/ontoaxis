package io.ontoaxis.aip.service.impl;

import java.util.Set;

import io.ontoaxis.aip.dto.ObservationDTO;
import io.ontoaxis.aip.dto.ObservationQueryDTO;
import io.ontoaxis.aip.repository.impl.JooqObservabilityRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 运行历史仅允许查询本人可见的助手与 AI 函数。查询范围和趋势共用条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObservabilityService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObservabilityService.class);

	private final JooqObservabilityRepository jooqObservabilityRepository;

	/**
	 * @param jooqObservabilityRepository 运行历史与性能查询
	 */
	public ObservabilityService(JooqObservabilityRepository jooqObservabilityRepository) {
		this.jooqObservabilityRepository = jooqObservabilityRepository;
	}

	/**
	 * @param grant 当前主体授权范围
	 * @param query 筛选和分页参数
	 * @return 可见的执行记录、分日统计与总览
	 */
	@Transactional(readOnly = true)
	public ObservationDTO executions(EffectiveAuthorizationDTO grant, ObservationQueryDTO query) {

		if (!grant.permissions().contains("aip:observability:read")) {
			LOG.warn("执行历史查询权限不足");
			throw new BusinessException(403, "AIP_OBSERVABILITY_DENIED", "没有执行历史查看权限");
		}
		PageRequest.validateSearch(query.keyword(), query.page(), query.pageSize());
		if (!Set.of("", "AGENT", "AI_LOGIC").contains(query.kind())
				|| !Set.of("", "SUCCEEDED", "FAILED", "RUNNING").contains(query.status()) || query.days() < 1
				|| query.days() > 30 || query.model().length() > 256 || query.resourceId().length() > 64
				|| query.keyword().indexOf(0) >= 0 || query.resourceId().indexOf(0) >= 0
				|| query.model().indexOf(0) >= 0 || query.release() != null && query.release() < 0
				|| query.minMs() != null && query.minMs() < 0 || query.maxMs() != null && query.maxMs() < 0
				|| query.maxMs() != null && query.minMs() != null && query.maxMs() < query.minMs()) {
			LOG.warn("执行历史查询范围不合法 days={}", query.days());
			throw new BusinessException(422, "AIP_OBSERVABILITY_QUERY", "请检查执行类型、版本、耗时区间及查询范围，最多查询最近 30 天");
		}
		var result = this.jooqObservabilityRepository.executions(grant, query);
		LOG.debug("查询执行历史 kind={} days={} page={} total={}", query.kind(), query.days(), query.page(),
				result.summary().executions());
		return result;
	}

}
