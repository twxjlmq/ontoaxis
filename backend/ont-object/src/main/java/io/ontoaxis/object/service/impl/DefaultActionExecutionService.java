package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.repository.impl.JooqActionRunRepository;
import io.ontoaxis.object.security.CurrentObjectAuthorization;
import io.ontoaxis.object.service.ActionApprovalGate;
import io.ontoaxis.object.service.ActionExecutionService;
import org.springframework.stereotype.Service;

/**
 * 在写事务外完成身份复核与失败处理。审核人与原发起人的权限独立校验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultActionExecutionService implements ActionExecutionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultActionExecutionService.class);

	private final ExecutionTracer executionTracer;

	private final JooqActionRunRepository runs;

	private final CurrentObjectAuthorization authorization;

	private final ActionTransactionService transactions;

	private final ActionApprovalGate approvals;

	/**
	 * @param runs 原始请求和执行记录
	 * @param authorization 有效授权复核
	 * @param transactions 原子命令
	 * @param approvals 审核人资格和决定
	 * @param executionTracer 跨动作及审核恢复的执行链路
	 */
	public DefaultActionExecutionService(JooqActionRunRepository runs, CurrentObjectAuthorization authorization,
			ActionTransactionService transactions, ActionApprovalGate approvals, ExecutionTracer executionTracer) {
		this.executionTracer = executionTracer;
		this.runs = runs;
		this.authorization = authorization;
		this.transactions = transactions;
		this.approvals = approvals;
	}

	@Override
	public ActionRunDTO automatedRun(AuthenticatedIdentity actor, String actionId, long version, String requestId) {
		this.authorization.requireActionExecution(actor);
		ActionRunDTO run = this.runs.loadActionRun(actor, requestId, false);
		if (!run.actionId().equalsIgnoreCase(actionId) || run.version() != version)
			throw new BusinessException(409, "ACTION_REQUEST_CONFLICT", "动作审核记录的动作标识或版本不匹配");
		return run;
	}

	@Override
	public ActionDefinitionDTO publishedDefinition(AuthenticatedIdentity actor, String actionId, long version) {
		this.authorization.requireActionExecution(actor);
		return this.transactions.publishedDefinition(actor, actionId, version);
	}

	@Override
	public ActionDefinitionDTO requireDefinition(AuthenticatedIdentity actor, String actionId, long version) {
		this.authorization.requireActionExecution(actor);
		return requireReviewer(actor, actionId, version);
	}

	@Override
	public ActionResultDTO preview(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request) {
		requireDefinition(actor, actionId, request.version());
		return this.transactions.preview(actor, actionId, request);
	}

	@Override
	public ActionRunDTO submitAutomated(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request) {
		this.authorization.requireActionExecution(actor);
		String id = UuidIdentifier.normalize(actionId);
		return this.runs.replay(actor, id, request).orElseGet(() -> submit(actor, id, request));
	}

	/**
	 * @param actor 发起人
	 * @param actionId 动作标识
	 * @param version 固定版本
	 * @return 已检查审核人资格和版本的定义
	 */
	private ActionDefinitionDTO requireReviewer(AuthenticatedIdentity actor, String actionId, long version) {
		ActionDefinitionDTO definition = this.transactions.definition(actor, actionId, version, false);
		this.approvals.requireReviewer(actor, definition.reviewer());
		return definition;
	}

	/**
	 * @param actor 发起人
	 * @param requestId 请求标识
	 * @return 已保存的动作状态
	 */
	@Override
	public ActionRunDTO detail(AuthenticatedIdentity actor, String requestId) {
		return runs.loadActionRun(actor, requestId, false);
	}

	/**
	 * @param actor 发起人
	 * @param actionId 动作标识
	 * @param request 请求参数和预期版本
	 * @return 当前执行记录，重复提交时返回原记录
	 */
	@Override
	public ActionRunDTO execute(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request) {
		var id = UuidIdentifier.normalize(actionId);
		this.authorization.requireActionExecution(actor);
		var prior = runs.replay(actor, id, request);
		if (prior.isPresent())
			return prior.get();
		try {
			return submit(actor, id, request);
		}
		catch (BusinessException ex) {
			LOG.warn("动作被拒绝 actionId={} requestId={} code={}", id, request.requestId(), ex.code(), ex);
			recordFailure(actor, id, request, ex.getMessage(), ex);
			throw ex;
		}
		catch (RuntimeException ex) {
			LOG.error("动作提交异常 actionId={} requestId={}", id, request.requestId(), ex);
			recordFailure(actor, id, request, "执行异常，请按请求标识检查服务日志", ex);
			throw ex;
		}
	}

	/** 只跟踪实际提交，已完成请求的幂等重放不产生第二次动作。 */
	private ActionRunDTO submit(AuthenticatedIdentity actor, String id, ActionRequestDTO request) {
		return this.executionTracer.call(actor, "ACTION", id, request.version(), request.requestId(), () -> {
			requireReviewer(actor, id, request.version());
			LOG.debug("提交动作 actionId={} requestId={}", id, request.requestId());
			return this.transactions.submit(actor, id, request);
		});
	}

	private void recordFailure(AuthenticatedIdentity actor, String id, ActionRequestDTO request, String message,
			RuntimeException failure) {
		try {
			transactions.failed(actor, id, request, message);
		}
		catch (RuntimeException secondary) {
			failure.addSuppressed(secondary);
			LOG.error("动作失败记录未写入 requestId={}", request.requestId(), secondary);
		}
	}

	@Override
	public ActionRunDTO resume(AuthenticatedIdentity actor, String requestId) {
		var prior = runs.loadActionRun(actor, requestId, false);
		if (!"PENDING".equals(prior.status()))
			return prior;
		var decision = approvals.decision(actor, requestId);
		if (!"APPROVED".equals(decision) && !"REJECTED".equals(decision))
			return prior;
		try {
			if ("APPROVED".equals(decision)) {
				this.approvals.requireApplicant(actor, prior);
				authorization.requireActionExecution(actor);
			}
			return this.executionTracer.call(actor, "ACTION", prior.actionId(), prior.version(), requestId,
					this.runs.executionParent(actor, requestId),
					() -> this.transactions.resume(actor, requestId, decision));
		}
		catch (BusinessException ex) {
			LOG.warn("审核后动作无法执行 requestId={} code={}", requestId, ex.code(), ex);
			if (ex.status() >= 500 || ex.status() == 429)
				throw ex;
			return transactions.refused(actor, requestId, ex.getMessage());
		}
		catch (RuntimeException ex) {
			LOG.error("审核后动作执行中断，等待重试 requestId={}", requestId, ex);
			throw ex;
		}
	}

}
