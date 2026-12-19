package io.ontoaxis.automation.service.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.automation.config.AutomationProperties;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationProgressDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.dto.AutomationStepStateDTO;
import io.ontoaxis.automation.dto.AutomationWorkDTO;
import io.ontoaxis.automation.repository.impl.JooqAutomationStepRepository;
import io.ontoaxis.automation.service.ApprovalService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;

/**
 * 逐步执行已发布的自动化。步骤间提交检查点，不跨函数、动作、审批持有事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationStepService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationStepService.class);

	private static final Set<String> COMPLETE = Set.of("SUCCEEDED", "SKIPPED", "SENT");

	private final AutomationQueueService automationQueueService;

	private final AutomationPlanService automationPlanService;

	private final AutomationEffectService automationEffectService;

	private final ApprovalService approvalService;

	private final AutomationProperties automationProperties;

	private final JooqAutomationStepRepository jooqAutomationStepRepository;

	/** 注入执行入口、恢复仓库及运行限制。 */
	public AutomationStepService(AutomationQueueService automationQueueService,
			AutomationPlanService automationPlanService, AutomationEffectService automationEffectService,
			ApprovalService approvalService, AutomationProperties automationProperties,
			JooqAutomationStepRepository jooqAutomationStepRepository) {
		this.automationQueueService = automationQueueService;
		this.automationPlanService = automationPlanService;
		this.automationEffectService = automationEffectService;
		this.approvalService = approvalService;
		this.automationProperties = automationProperties;
		this.jooqAutomationStepRepository = jooqAutomationStepRepository;
	}

	/** 在恢复时仅从已完成的步骤还原下游依赖，不重新调用效果。 */
	public void execute(AuthenticatedIdentity actor, AutomationWorkDTO work) {
		var admission = this.automationQueueService.admit(actor, work);
		var run = new Execution(work, admission.event());
		if (!admission.reason().isEmpty()) {
			run.save(null, "SKIPPED", admission.reason(), 0);
			return;
		}
		var states = this.jooqAutomationStepRepository.states(work.run().id());
		if (states.size() != work.definition().steps().size())
			throw new IllegalStateException("自动化步骤与发布版本不一致");
		var needed = requiredOutputs(work.definition(), states);
		for (var state : states) {
			var step = work.definition().steps().get(state.position() - 1);
			if (COMPLETE.contains(state.status())) {
				boolean restoreOutput = state.output() != null && needed.contains(step.key());
				if (restoreOutput) {
					LOG.trace("恢复步骤输出前复核数据权限 runId={} position={}", work.run().id(), state.position());
					if (step.bindings().values().stream().anyMatch(AutomationDefinitionDTO::isSetBinding))
						this.automationEffectService.validate(actor, work.definition().effect(step, step.bindings()));
					this.automationPlanService.requireReusableOutput(actor, work.definition(), step);
				}
				run.restore(step, state, restoreOutput);
				continue;
			}
			if (!run.advance(actor, step, state))
				return;
		}
		run.save(null, "SUCCEEDED", "执行完成", 0);
	}

	/** 逆向找到未执行步骤依赖的完整链路。已消费、跳过的分支不应因无关历史输出阻塞恢复。 */
	static Set<String> requiredOutputs(AutomationDefinitionDTO rule, List<AutomationStepStateDTO> states) {
		Set<String> needed = new HashSet<>();
		for (var state : states.reversed()) {
			var step = rule.steps().get(state.position() - 1);
			if (COMPLETE.contains(state.status()) && (state.output() == null || !needed.contains(step.key())))
				continue;
			if (!step.condition().isEmpty())
				needed.add(step.condition());
			for (String value : step.bindings().values())
				if (value.startsWith("$step."))
					needed.add(value.substring(6));
		}
		return needed;
	}

	/** 当前领取者私有的步骤上下文，禁止将函数值或绑定参数写入日志。 */
	private final class Execution {

		private final AutomationWorkDTO work;

		private final AutomationEventDTO event;

		private final Map<String, String> outputs = new HashMap<>();

		private long targetVersion;

		private String function;

		private String action;

		private String notice;

		/** 以原始事件版本作为首次写入的乐观锁。 */
		Execution(AutomationWorkDTO work, AutomationEventDTO event) {
			this.work = work;
			this.event = event;
			this.targetVersion = work.run().eventVersion();
			this.function = work.run().functionStatus();
			this.action = work.run().actionStatus();
			this.notice = work.run().notificationStatus();
		}

		/** 只恢复后续步骤需要的内部结果。 */
		void restore(AutomationStepDTO step, AutomationStepStateDTO state, boolean includeOutput) {
			if (includeOutput && state.output() != null)
				this.outputs.put(step.key(), state.output());
			if (state.objectVersion() != null)
				this.targetVersion = state.objectVersion();
		}

		/**
		 * @return 当前步骤确认成功且未暂停，才可以开始下一步
		 */
		boolean advance(AuthenticatedIdentity actor, AutomationStepDTO step, AutomationStepStateDTO state) {
			if (!save(null, "RUNNING", "执行第 " + state.position() + " 步", this.work.failures()))
				return false;
			try {
				if (!automationPlanService.selected(step, this.outputs))
					return save(state.finish("SKIPPED", null, null), "RUNNING", "分支条件未满足或依赖步骤已跳过",
							this.work.failures());
				var result = invokeStepTarget(actor, step, state);
				switch (result.status()) {
					case "PENDING" -> {
						save(result, "PENDING", "等待审批", 0);
						return false;
					}
					case "REJECTED" -> {
						save(result, "SKIPPED", "审批未通过", 0);
						return false;
					}
					case "SUCCEEDED", "SENT", "SKIPPED" -> {
						if (step.requireTrue() && !"true".equals(this.outputs.get(step.key()))) {
							save(result, "SKIPPED", "函数返回假，后续步骤已停止", 0);
							return false;
						}
						restore(step, result, true);
						return save(result, "RUNNING", "SKIPPED".equals(result.status()) ? "已按通知偏好跳过" : "步骤已完成",
								this.work.failures());
					}
					default -> throw new BusinessException(409, "AUTOMATION_EFFECT_FAILED", "步骤执行失败");
				}
			}
			catch (RuntimeException failure) {
				int failures = this.work.failures() + 1;
				String reason = failure instanceof BusinessException business ? business.code() : "EXECUTION_ERROR";
				ExecutionTracer.failed(reason);
				if (failures >= automationProperties.maxAttempts())
					LOG.error("自动化步骤重试耗尽 runId={} position={} kind={} code={} failures={}", this.work.run().id(),
							state.position(), step.kind(), reason, failures, failure);
				else
					LOG.warn("自动化步骤失败 runId={} position={} kind={} code={} failures={}", this.work.run().id(),
							state.position(), step.kind(), reason, failures, failure);
				var failed = "PENDING".equals(state.status()) ? state : state.finish("FAILED", null, null);
				save(failed, failures >= automationProperties.maxAttempts() ? "DEAD" : "RETRY",
						"第 " + state.position() + " 步失败（" + reason + "）", failures);
				return false;
			}
		}

		/**
		 * @return 动作、通知使用步骤唯一请求号，审批以运行及步骤编码去重
		 */
		private AutomationStepStateDTO invokeStepTarget(AuthenticatedIdentity actor, AutomationStepDTO step,
				AutomationStepStateDTO state) {
			var rule = this.work.definition();
			var bound = automationPlanService.bind(rule, step, this.outputs);
			return switch (step.kind()) {
				case "FUNCTION", "AGENT" -> {
					String value = "AGENT".equals(step.kind())
							? automationPlanService.answer(actor, rule, step, bound, this.event, state.effectId())
							: automationEffectService.compute(actor, bound, this.event);
					this.outputs.put(step.key(), value);
					boolean needed = rule.steps()
						.stream()
						.skip(state.position())
						.anyMatch(next -> next.condition().equals(step.key())
								|| next.bindings().containsValue("$step." + step.key()));
					yield state.finish("SUCCEEDED", needed ? value : null, null);
				}
				case "ACTION" -> {
					var run = automationEffectService.action(actor, bound, this.event, state.effectId(),
							this.targetVersion, "PENDING".equals(state.status()));
					var result = run.result();
					Long version = result != null && this.event.id().equalsIgnoreCase(result.objectId())
							? result.objectVersion() : null;
					yield state.finish(run.status(), null, version);
				}
				case "APPROVAL" -> {
					String status = approvalService.request(actor, this.work.run().id(), this.work.run().release(),
							step.key(), step.name(), step.reviewers());
					yield state.finish(status, null, null);
				}
				case "NOTIFY" ->
					state.finish(automationEffectService.notifyOwner(actor, bound, state.effectId()), null, null);
				default -> throw new IllegalStateException("无法识别的自动化步骤");
			};
		}

		/**
		 * @return 当前租约成功提交。运行摘要以各类效果的最近一步为准。
		 */
		boolean save(AutomationStepStateDTO state, String status, String message, int failures) {
			if (state != null) {
				String kind = this.work.definition().steps().get(state.position() - 1).kind();
				switch (kind) {
					case "FUNCTION", "AGENT" -> this.function = state.status();
					case "ACTION" -> this.action = state.status();
					case "NOTIFY" -> this.notice = state.status();
					default -> LOG.trace("自动化审批进度 runId={} state={}", this.work.run().id(), state.status());
				}
			}
			int delay = switch (status) {
				case "RUNNING" -> automationProperties.leaseSeconds();
				case "RETRY", "PENDING" -> automationProperties.retrySeconds();
				default -> 0;
			};
			boolean saved = automationQueueService.checkpointStep(this.work.lease(), new AutomationProgressDTO(status,
					message, this.function, this.action, this.notice, failures, delay), state);
			if (!saved)
				ExecutionTracer.failed("AUTOMATION_LEASE_LOST");
			if (saved && !"RUNNING".equals(status) && !"PENDING".equals(status))
				LOG.info("自动化步骤执行结论 runId={} status={}", this.work.run().id(), status);
			return saved;
		}

	}

}
