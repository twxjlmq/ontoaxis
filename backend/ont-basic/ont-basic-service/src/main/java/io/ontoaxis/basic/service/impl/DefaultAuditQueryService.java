package io.ontoaxis.basic.service.impl;

import java.time.OffsetDateTime;

import io.ontoaxis.basic.audit.AuditCategory;
import io.ontoaxis.basic.dto.AuditEntryDTO;
import io.ontoaxis.basic.repository.ChangeAuditLogRepository;
import io.ontoaxis.basic.service.AuditQueryService;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 分类查询管理和会话审计的业务实现。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultAuditQueryService implements AuditQueryService {

	private final ChangeAuditLogRepository changeAuditLogRepository;

	/**
	 * 注入分类查询管理和会话审计的依赖。
	 * @param changeAuditLogRepository 审计查询仓储
	 */
	public DefaultAuditQueryService(ChangeAuditLogRepository changeAuditLogRepository) {
		this.changeAuditLogRepository = changeAuditLogRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<AuditEntryDTO> findEntries(UserDataScopeDTO scope, AuditCategory category, String query,
			OffsetDateTime start, OffsetDateTime end, int page, int pageSize) {
		PageRequest.validateSearch(query, page, pageSize);
		if (start != null && end != null && !start.isBefore(end))
			throw new BusinessException(400, "INVALID_TIME_RANGE", "结束时间必须晚于开始时间");
		return this.changeAuditLogRepository.findEntries(scope, category, query.strip(), start, end, page, pageSize);
	}

}
