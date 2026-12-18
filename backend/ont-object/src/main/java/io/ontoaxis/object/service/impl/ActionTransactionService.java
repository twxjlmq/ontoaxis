package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.repository.impl.JooqActionRunRepository;
import io.ontoaxis.object.repository.impl.JooqActionTypeRepository;
import io.ontoaxis.object.service.ActionApprovalGate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 动作命令侧事务。提交只依赖当前 PG 状态，实例变更、事件和成功结论共同生效。 审批等待期间不保留数据库锁或事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ActionTransactionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ActionTransactionService.class);

	private final JooqActionTypeRepository types;

	private final JooqActionRunRepository runs;

	private final ActionMutationService mutations;

	private final ActionApprovalGate approvals;

	/**
	 * @param types 当前动作目录
	 * @param runs 幂等凭证及历史
	 * @param mutations 对象和关联变更规则
	 * @param approvals 审批门禁
	 */
	public ActionTransactionService(JooqActionTypeRepository types, JooqActionRunRepository runs,
			ActionMutationService mutations, ActionApprovalGate approvals) {
		this.types = types;
		this.runs = runs;
		this.mutations = mutations;
		this.approvals = approvals;
	}

	/**
	 * @param actor 原发起人
	 * @param actionId 动作类型或空串
	 * @param objectId 来源对象或空串
	 * @param page 页码
	 * @param size 每页条数
	 * @return 该发起人的动作历史
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ActionRunDTO> history(AuthenticatedIdentity actor, String actionId, String objectId, int page,
			int size) {
		PageRequest.validateSearch("", page, size);
		return runs.list(actor, actionId, objectId, page, size);
	}

	/**
	 * @param actor 当前发起人
	 * @param actionId 动作类型标识
	 * @param request 待校验参数
	 * @return 无副作用的变更预览
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ActionResultDTO preview(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request) {
		var definition = definition(actor, actionId, request.version(), false);
		LOG.debug("预检查动作 actionId={} version={}", actionId, request.version());
		return mutations.apply(actor, definition, request, true);
	}

	/** 重新核验可写字段、条件与关联端点，防止已失效的动作被应用引用。 */
	void validateBinding(AuthenticatedIdentity actor, ActionDefinitionDTO definition) {
		this.mutations.validate(actor, definition, false);
	}

	/**
	 * @param actor 当前发起人
	 * @param actionId 动作类型标识
	 * @param version 调用方确认的版本
	 * @param lock 执行阶段才锁定动作类型
	 * @return 允许本次提交的可信定义
	 */
	public ActionDefinitionDTO definition(AuthenticatedIdentity actor, String actionId, long version, boolean lock) {
		var type = types.get(actor, actionId, lock);
		if (type.version() != version)
			throw new BusinessException(409, "ACTION_CONFLICT", "动作版本已变更，请刷新后重新提交");
		if ("DEPRECATED".equals(type.definition().status()))
			throw new BusinessException(409, "ACTION_DEPRECATED", "动作类型已弃用");
		return type.definition();
	}

	/**
	 * @param actor 原发起人
	 * @param actionId 动作标识
	 * @param version 首次提交时的版本
	 * @return 原始请求绑定的动作定义
	 */
	public ActionDefinitionDTO publishedDefinition(AuthenticatedIdentity actor, String actionId, long version) {
		return this.types.historical(actor, actionId, version).definition();
	}

	/**
	 * 锁定已校验的定义版本后再领取幂等键，不读取客户端提交的审核结论。
	 * @param actor 原发起人
	 * @param actionId 动作标识
	 * @param request 待执行请求
	 * @return 已提交结果、待审核状态或先前执行结论
	 */
	@Transactional
	public ActionRunDTO submit(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request) {
		var value = definition(actor, actionId, request.version(), true);
		mutations.validate(actor, value);
		if (!runs.insert(actor, actionId, request, "PENDING", "等待审核"))
			return runs.replay(actor, actionId, request).orElseThrow();
		if (value.reviewer().isEmpty())
			return apply(actor, value, request);
		mutations.apply(actor, value, request, true);
		String summary = value.effect() + " · " + value.code();
		if (!request.objectId().isEmpty())
			summary += " · 对象 " + request.objectId();
		if (!request.targetId().isEmpty())
			summary += " · 目标 " + request.targetId();
		var affected = new java.util.LinkedHashSet<>(value.parameters());
		affected.addAll(value.defaults().keySet());
		if (!affected.isEmpty())
			summary += " · 属性 " + String.join("、", affected);
		approvals.submit(actor, request.requestId(), value.reviewer(), value.name(), summary);
		LOG.info("动作进入审核 actionId={} requestId={}", actionId, request.requestId());
		return runs.get(actor, request.requestId(), false);
	}

	/**
	 * 审批凭证在事务内再次核实。回调只认原始请求，不接收替换参数。
	 * @param actor 原发起人
	 * @param requestId 幂等键
	 * @param decision 已完成授权检查的审批结论
	 * @return 已提交的执行结果
	 */
	@Transactional
	public ActionRunDTO resume(AuthenticatedIdentity actor, String requestId, String decision) {
		var prior = runs.get(actor, requestId, true);
		if (!"PENDING".equals(prior.status()))
			return prior;
		if (!decision.equals(approvals.decision(actor, requestId)))
			throw new BusinessException(409, "ACTION_DECISION_CHANGED", "审核状态已变化");
		if ("REJECTED".equals(decision)) {
			String comment = approvals.rejectionComment(actor, requestId);
			String message = comment.isBlank() ? "审核已拒绝" : "审核已拒绝，意见为“" + comment + "”";
			return runs.finish(actor, requestId, "REJECTED", message, null);
		}
		if (!"APPROVED".equals(decision))
			return prior;
		var value = definition(actor, prior.actionId(), prior.version(), true);
		if (value.reviewer().isEmpty())
			throw new BusinessException(409, "ACTION_REVIEW_INVALID", "审核凭证与动作不匹配");
		mutations.validate(actor, value);
		return apply(actor, value, runs.approvedRequest(actor, requestId));
	}

	private ActionRunDTO apply(AuthenticatedIdentity actor, ActionDefinitionDTO value, ActionRequestDTO request) {
		var result = mutations.apply(actor, value, request, false);
		var run = runs.finish(actor, request.requestId(), "SUCCEEDED", "执行成功", result);
		LOG.info("动作变更已写入 requestId={} effect={} version={}", request.requestId(), value.effect(), request.version());
		return run;
	}

	/**
	 * 初次命令回滚后单独记录失败，重复请求不能覆盖原凭证。
	 * @param actor 发起人
	 * @param actionId 动作标识
	 * @param request 原命令
	 * @param message 可公开的失败原因
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void failed(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request, String message) {
		runs.insert(actor, actionId, request, "FAILED", message);
	}

	/**
	 * 仅业务拒绝结束待审命令。系统异常保留原命令供恢复。
	 * @param actor 发起人
	 * @param requestId 待审命令
	 * @param message 可公开的失败原因
	 * @return 已保存的结论
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public ActionRunDTO refused(AuthenticatedIdentity actor, String requestId, String message) {
		var run = runs.get(actor, requestId, true);
		return "PENDING".equals(run.status()) ? runs.finish(actor, requestId, "FAILED", message, null) : run;
	}

}
