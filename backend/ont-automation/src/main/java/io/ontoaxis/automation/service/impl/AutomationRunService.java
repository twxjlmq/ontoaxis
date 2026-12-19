package io.ontoaxis.automation.service.impl;

import io.ontoaxis.automation.dto.AutomationPreviewDTO;
import io.ontoaxis.automation.dto.AutomationRunDTO;
import io.ontoaxis.automation.repository.impl.JooqAutomationRunRepository;
import io.ontoaxis.automation.security.AutomationExecutionAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 仅允许负责人管理运行，人工重试复用原规则版本与动作幂等标识。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationRunService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationRunService.class);

	private final AutomationCatalogService automationCatalogService;

	private final AutomationTriggerService automationTriggerService;

	private final AutomationEffectService automationEffectService;

	private final AutomationExecutionAccess automationExecutionAccess;

	private final JooqAutomationRunRepository jooqAutomationRunRepository;

	/** 通过目录及执行入口复核版本、归属与运行资格。 */
	public AutomationRunService(AutomationCatalogService automationCatalogService,
			AutomationTriggerService automationTriggerService, AutomationEffectService automationEffectService,
			JooqAutomationRunRepository jooqAutomationRunRepository,
			AutomationExecutionAccess automationExecutionAccess) {
		this.automationExecutionAccess = automationExecutionAccess;
		this.automationCatalogService = automationCatalogService;
		this.automationTriggerService = automationTriggerService;
		this.automationEffectService = automationEffectService;
		this.jooqAutomationRunRepository = jooqAutomationRunRepository;
	}

	/**
	 * @return 保存版本一致时的测试结果
	 */
	public AutomationPreviewDTO preview(AuthenticatedIdentity actor, String id, long version) {
		return this.automationTriggerService.preview(actor,
				this.automationCatalogService.current(actor, id, version).definition());
	}

	/**
	 * @return 按规则和可选死信条件过滤后的运行历史
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AutomationRunDTO> list(AuthenticatedIdentity actor, String id, String status, int page,
			int size) {
		PageRequest.validateSearch("", page, size);
		if (!status.isEmpty() && !"DEAD".equals(status))
			throw new BusinessException(400, "INVALID_STATUS", "无效的运行状态");
		this.automationCatalogService.summary(actor, id);
		return this.jooqAutomationRunRepository.list(actor, id, status, page, size,
				this.automationExecutionAccess.visibleSources(actor));
	}

	/**
	 * @return 原运行重新入队后的状态
	 */
	@Transactional
	public AutomationRunDTO retry(AuthenticatedIdentity actor, String id, String runId) {
		var run = this.jooqAutomationRunRepository.find(actor, id, runId);
		var rule = this.automationCatalogService.detail(actor, id, run.release()).definition();
		this.automationEffectService.authorize(actor, rule);
		if (rule.usesSavedSet()) {
			this.automationEffectService.reserve(actor, rule.schedule().setId());
			this.automationEffectService.scope(actor, rule);
		}
		this.jooqAutomationRunRepository.retry(actor, id, runId, run.attempts());
		LOG.info("人工重试自动化 ruleId={} runId={} release={}", id, runId, run.release());
		return this.jooqAutomationRunRepository.find(actor, id, runId);
	}

}
