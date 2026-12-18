package io.ontoaxis.automation.service.impl;

import java.util.HashSet;
import java.util.List;

import io.ontoaxis.automation.dto.AutomationApprovalDTO;
import io.ontoaxis.automation.repository.impl.JooqAutomationApprovalRepository;
import io.ontoaxis.automation.service.ApprovalService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 发布时校验各级审批资格。运行时按固定版本提交，人工决定由授权入口实时鉴权。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationApprovalService implements ApprovalService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationApprovalService.class);

	private final ActionReviewerService actionReviewerService;

	private final JooqAutomationApprovalRepository jooqAutomationApprovalRepository;

	/**
	 * @param actionReviewerService 审批资格查询
	 * @param jooqAutomationApprovalRepository 顺序审批持久化
	 */
	public AutomationApprovalService(ActionReviewerService actionReviewerService,
			JooqAutomationApprovalRepository jooqAutomationApprovalRepository) {
		this.actionReviewerService = actionReviewerService;
		this.jooqAutomationApprovalRepository = jooqAutomationApprovalRepository;
	}

	@Override
	public void validate(AuthenticatedIdentity actor, List<String> reviewers) {
		if (reviewers == null || reviewers.isEmpty() || reviewers.size() > 10) {
			throw new BusinessException(422, "INVALID_APPROVAL_LEVELS", "每个审批步骤需指定 1 至 10 名审批人");
		}
		var seen = new HashSet<String>();
		for (String reviewer : reviewers) {
			if (reviewer == null || reviewer.isBlank() || reviewer.length() > 255 || reviewer.indexOf(0) >= 0
					|| actor.subject().equals(reviewer) || !seen.add(reviewer)
					|| !this.actionReviewerService.eligible(actor, reviewer)) {
				LOG.warn("自动化审批人校验失败 levels={}", reviewers.size());
				throw new BusinessException(422, "INVALID_APPROVAL_REVIEWER", "请选择具备审核权限的其他用户，同一步骤内审批人不能重复");
			}
		}
	}

	@Override
	@Transactional
	public String request(AuthenticatedIdentity actor, String runId, long release, String stepKey, String stepName,
			List<String> reviewers) {
		String status = this.jooqAutomationApprovalRepository.request(actor, runId, release, stepKey, stepName,
				reviewers);
		LOG.debug("自动化审批步骤状态 runId={} release={} step={} status={}", runId, release, stepKey, status);
		return "APPROVED".equals(status) ? "SUCCEEDED" : status;
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AutomationApprovalDTO> list(AuthenticatedIdentity actor, int page, int size) {
		PageRequest.validateSearch("", page, size);
		return this.jooqAutomationApprovalRepository.list(actor, page, size);
	}

	@Override
	@Transactional
	public void decide(AuthenticatedIdentity actor, String id, boolean approve, String comment) {
		if (comment == null || comment.length() > 500 || comment.indexOf(0) >= 0) {
			throw new BusinessException(422, "INVALID_APPROVAL_COMMENT", "请提供不超过 500 个字符的有效审批意见");
		}
		boolean changed = this.jooqAutomationApprovalRepository.decide(actor, id, approve, comment.strip());
		LOG.info("处理自动化审批 approvalId={} approved={} changed={}", id, approve, changed);
	}

}
