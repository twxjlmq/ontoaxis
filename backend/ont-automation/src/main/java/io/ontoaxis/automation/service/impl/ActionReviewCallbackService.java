package io.ontoaxis.automation.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.service.ActionExecutionService;

import org.springframework.stereotype.Service;

/**
 * 审核决定提交后按原发起人恢复命令。失败可重交相同决定补齐执行结果，依赖动作请求幂等。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ActionReviewCallbackService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ActionReviewCallbackService.class);

	private final ActionReviewService actionReviewService;

	private final ActionExecutionService actionExecutionService;

	/**
	 * @param actionReviewService 持久化待办
	 * @param actionExecutionService 动作执行入口
	 */
	public ActionReviewCallbackService(ActionReviewService actionReviewService,
			ActionExecutionService actionExecutionService) {
		this.actionReviewService = actionReviewService;
		this.actionExecutionService = actionExecutionService;
	}

	/**
	 * @param actor 登录审核人
	 * @param id 申请标识
	 * @param approve 是否通过
	 * @param comment 审核意见
	 */
	public void applyReviewDecision(AuthenticatedIdentity actor, String id, boolean approve, String comment) {
		var decision = actionReviewService.decide(actor, id, approve, comment);
		if (!"PENDING".equals(decision.executionStatus())) {
			LOG.debug("动作审核重复提交 requestId={}", id);
			return;
		}
		try {
			var result = actionExecutionService.resume(decision.applicant(), id);
			actionReviewService.complete(actor, id, result.status(), result.message());
			LOG.info("审核后执行动作 requestId={} approved={} status={}", id, approve, result.status());
		}
		catch (RuntimeException failure) {
			LOG.error("已保存审核结论，动作回调待重试 requestId={}", id, failure);
			throw new BusinessException(503, "ACTION_CALLBACK_PENDING", "审核结论已保存，请使用相同意见重试以确认执行结果");
		}
	}

}
