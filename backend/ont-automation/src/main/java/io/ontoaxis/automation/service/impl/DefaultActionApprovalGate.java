package io.ontoaxis.automation.service.impl;

import java.util.Set;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.repository.impl.JooqActionReviewRepository;
import io.ontoaxis.automation.security.AutomationExecutionAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.DatasetPublicationReader;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.service.ActionApprovalGate;
import io.ontoaxis.object.service.ObjectEventFeed;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 与动作写入共同创建审核凭证。读取凭证仅查本模块的可信记录，不回调动作执行服务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultActionApprovalGate implements ActionApprovalGate {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultActionApprovalGate.class);

	private final JooqActionReviewRepository jooqActionReviewRepository;

	private final ActionReviewerService actionReviewerService;

	private final AutomationExecutionAccess automationExecutionAccess;

	private final ObjectEventFeed objectEventFeed;

	private final DatasetPublicationReader datasetPublicationReader;

	/**
	 * @param jooqActionReviewRepository 审核单仓储
	 * @param actionReviewerService 审核人资格核验
	 * @param automationExecutionAccess 规则执行人的当前授权
	 * @param objectEventFeed 对象事件的可见属性
	 * @param datasetPublicationReader 数据集当前可见性
	 */
	public DefaultActionApprovalGate(JooqActionReviewRepository jooqActionReviewRepository,
			ActionReviewerService actionReviewerService, AutomationExecutionAccess automationExecutionAccess,
			ObjectEventFeed objectEventFeed, DatasetPublicationReader datasetPublicationReader) {
		this.jooqActionReviewRepository = jooqActionReviewRepository;
		this.actionReviewerService = actionReviewerService;
		this.automationExecutionAccess = automationExecutionAccess;
		this.objectEventFeed = objectEventFeed;
		this.datasetPublicationReader = datasetPublicationReader;
	}

	@Override
	public void requireApplicant(AuthenticatedIdentity actor, ActionRunDTO request) {
		this.jooqActionReviewRepository.findAutomation(actor, request.id(), request.actionId()).ifPresent(rule -> {
			if (rule.actionVersion() != request.version())
				throw new BusinessException(409, "AUTOMATION_VERSION", "动作请求与自动化绑定版本不一致");
			AuthenticatedIdentity owner = this.automationExecutionAccess.authorizeWorker(actor, rule);
			requireSource(owner, rule);
			LOG.debug("自动化审批回调复核通过 requestId={}", request.id());
		});
	}

	/**
	 * @param owner 已重新鉴权的执行人
	 * @param rule 触发时的规则
	 */
	private void requireSource(AuthenticatedIdentity owner, AutomationDefinitionDTO rule) {
		if ("TIME".equals(rule.triggerType()))
			return;
		if ("DATASET".equals(rule.triggerType())) {
			this.datasetPublicationReader.latest(owner, rule.sourceId());
			return;
		}
		Set<String> visible = this.objectEventFeed.properties(owner, rule.sourceId());
		AutomationPlanService.requireVisible(rule, visible);
	}

	@Override
	public void requireReviewer(AuthenticatedIdentity actor, String reviewer) {
		if (!reviewer.isBlank() && !actionReviewerService.eligible(actor, reviewer)) {
			LOG.warn("审核人资格校验未通过");
			throw new BusinessException(422, "INVALID_REVIEWER", "请指定本人以外且拥有审核权限的用户");
		}
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void submit(AuthenticatedIdentity actor, String requestId, String reviewer, String name, String summary) {
		if (reviewer.isBlank() || reviewer.equals(actor.subject()))
			throw new BusinessException(422, "INVALID_REVIEWER", "审核人缺失或与申请人相同");
		jooqActionReviewRepository.insert(actor, requestId, reviewer, name, summary);
		LOG.debug("登记动作审核申请 requestId={}", requestId);
	}

	@Override
	public String decision(AuthenticatedIdentity actor, String requestId) {
		return jooqActionReviewRepository.decision(actor, requestId);
	}

	@Override
	public String rejectionComment(AuthenticatedIdentity actor, String requestId) {
		return jooqActionReviewRepository.rejectionComment(actor, requestId);
	}

}
