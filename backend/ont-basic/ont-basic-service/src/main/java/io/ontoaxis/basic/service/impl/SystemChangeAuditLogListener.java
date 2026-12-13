package io.ontoaxis.basic.service.impl;

import io.ontoaxis.core.audit.ChangeAuditLogService;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 在业务提交后记录基础模块准备的审计数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class SystemChangeAuditLogListener {

	private static final Logger logger = LoggerFactory.getLogger(SystemChangeAuditLogListener.class);

	private final ChangeAuditLogService changeAuditLogService;

	/**
	 * @param changeAuditLogService 独立事务审计持久化用例
	 */
	public SystemChangeAuditLogListener(ChangeAuditLogService changeAuditLogService) {
		this.changeAuditLogService = changeAuditLogService;
	}

	/**
	 * @param change 业务仓储发布的白名单审计数据
	 */
	@TransactionalEventListener(fallbackExecution = true)
	public void onChangeAuditLog(ChangeAuditLogDTO change) {
		try {
			this.changeAuditLogService.recordChange(change);
		}
		catch (RuntimeException exception) {
			logger.warn("系统变更审计失败，分类={}", exception.getClass().getSimpleName());
		}
	}

}
