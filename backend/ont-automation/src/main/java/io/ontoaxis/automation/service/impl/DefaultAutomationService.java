package io.ontoaxis.automation.service.impl;

import io.ontoaxis.automation.config.AutomationProperties;
import io.ontoaxis.automation.dto.AutomationProgressDTO;
import io.ontoaxis.automation.dto.AutomationWorkDTO;
import io.ontoaxis.automation.service.AutomationService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.stereotype.Service;

/**
 * 自动化工作线程按固定版本执行，先提交步骤进度再开始下一项业务效果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultAutomationService implements AutomationService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultAutomationService.class);

	private final ExecutionTracer executionTracer;

	private final AutomationQueueService automationQueueService;

	private final AutomationStepService automationStepService;

	private final AutomationEffectService automationEffectService;

	private final AutomationProperties automationProperties;

	/** 复用规则预检和效果适配，编排层不持有数据库事务。 */
	public DefaultAutomationService(AutomationQueueService automationQueueService,
			AutomationStepService automationStepService, AutomationEffectService automationEffectService,
			AutomationProperties automationProperties, ExecutionTracer executionTracer) {
		this.executionTracer = executionTracer;
		this.automationQueueService = automationQueueService;
		this.automationStepService = automationStepService;
		this.automationEffectService = automationEffectService;
		this.automationProperties = automationProperties;
	}

	@Override
	public void dispatch() {
		int limit = this.automationProperties.batchSize();
		try {
			int remaining = limit;
			for (int i = 0; i < limit && remaining > 0; i++) {
				int scanned = this.automationQueueService.collect(remaining);
				if (scanned < 0)
					break;
				remaining -= scanned;
				LOG.trace("检查自动化订阅 batch={}", i + 1);
			}
		}
		catch (RuntimeException failure) {
			LOG.error("自动化事件入队失败，游标已回滚", failure);
		}
		for (int i = 0; i < limit; i++) {
			var work = this.automationQueueService.claim().orElse(null);
			if (work == null)
				return;
			this.executionTracer.resume(work.lease().owner(), work.run().ruleId(), work.run().release(),
					work.run().id(), work.source(), () -> {
						executeAutomation(work);
						return null;
					});
		}
	}

	/**
	 * @param work 仅处理本次领取的已提交事件
	 */
	private void executeAutomation(AutomationWorkDTO work) {
		var rule = work.definition();
		var lease = work.lease();
		Steps progress = new Steps(work);
		if (work.failures() >= this.automationProperties.maxAttempts()) {
			ExecutionTracer.failed("AUTOMATION_ATTEMPTS_EXHAUSTED");
			LOG.error("自动化中断次数达到上限 runId={} failures={}", lease.id(), work.failures());
			progress.save("DEAD", "运行多次中断，请核实效果后重试", work.failures(), 0);
			return;
		}
		String stage = "授权";
		try {
			var actor = this.automationEffectService.authorizeWorker(lease.owner(), rule);
			if (!rule.steps().isEmpty()) {
				stage = "步骤编排";
				this.automationStepService.execute(actor, work);
				return;
			}
			boolean pending = "PENDING".equals(progress.action);
			boolean noticeOnly = "SUCCEEDED".equals(progress.action)
					|| ("NONE".equals(progress.action) && "FAILED".equals(progress.notification));
			if (pending) {
				stage = "审核查询";
				progress.action = this.automationEffectService.pendingStatus(actor, rule, work.actionRequestId());
			}
			else if (!noticeOnly) {
				stage = "事件读取";
				var admission = this.automationQueueService.admit(actor, work);
				var event = admission.event();
				if (!admission.reason().isEmpty()) {
					progress.skip(admission.reason());
					return;
				}
				String result = "";
				if (!rule.functionId().isEmpty()) {
					stage = "函数计算";
					if (!progress.start(stage))
						return;
					result = this.automationEffectService.compute(actor, rule, event);
					progress.function = "SUCCEEDED";
					if (rule.requireTrue() && !"true".equals(result)) {
						progress.skip("函数返回假，未继续执行");
						return;
					}
				}
				if (!rule.actionId().isEmpty()) {
					stage = "提交动作";
					if (!progress.start(stage))
						return;
					progress.action = this.automationEffectService.submit(actor, rule, event, result,
							work.actionRequestId(), false);
				}
			}
			if (!rule.actionId().isEmpty()) {
				switch (progress.action) {
					case "PENDING" -> {
						progress.save("PENDING", "等待人工审核", 0, this.automationProperties.retrySeconds());
						return;
					}
					case "REJECTED" -> {
						progress.skip("审核未通过");
						return;
					}
					case "SUCCEEDED" -> LOG.debug("自动化动作已完成 runId={}", lease.id());
					default -> throw new BusinessException(409, "ACTION_FAILED", "动作执行失败");
				}
			}
			if (!rule.notification().isBlank()) {
				stage = "发送通知";
				if (!progress.start(stage))
					return;
				progress.notification = this.automationEffectService.notifyOwner(actor, rule, lease.id());
			}
			progress.save("SUCCEEDED", "执行完成", 0, 0);
		}
		catch (RuntimeException failure) {
			int count = work.failures() + 1;
			String state = count >= this.automationProperties.maxAttempts() ? "DEAD" : "RETRY";
			String reason = failure instanceof BusinessException business ? business.code() : "EXECUTION_ERROR";
			ExecutionTracer.failed(reason);
			if ("DEAD".equals(state))
				LOG.error("自动化重试耗尽 ruleId={} runId={} stage={} code={} failures={}", lease.input(), lease.id(), stage,
						reason, count, failure);
			else
				LOG.warn("自动化执行失败 ruleId={} runId={} stage={} code={} failures={}", lease.input(), lease.id(), stage,
						reason, count, failure);
			switch (stage) {
				case "函数计算" -> progress.function = "FAILED";
				case "提交动作" -> progress.action = "FAILED";
				case "发送通知" -> progress.notification = "FAILED";
				default -> LOG.debug("自动化效果未启动 runId={}", lease.id());
			}
			progress.save(state, stage + "失败（" + reason + "）", count, this.automationProperties.retrySeconds());
		}
	}

	/** 单次执行在内存中的步骤状态，变更只允许通过租约检查点持久化。 */
	private final class Steps {

		private final AutomationWorkDTO work;

		private String function;

		private String action;

		private String notification;

		/**
		 * @param work 恢复上次已确认步骤
		 */
		Steps(AutomationWorkDTO work) {
			this.work = work;
			this.function = work.run().functionStatus();
			this.action = work.run().actionStatus();
			this.notification = work.run().notificationStatus();
		}

		/**
		 * @return 确认仍持有租约后才允许进入下一步
		 */
		boolean start(String stage) {
			return save("RUNNING", stage, this.work.failures(), automationProperties.leaseSeconds());
		}

		/**
		 * @param reason 跳过原因
		 */
		void skip(String reason) {
			if ("READY".equals(this.function))
				this.function = "SKIPPED";
			if ("READY".equals(this.action))
				this.action = "SKIPPED";
			if ("READY".equals(this.notification))
				this.notification = "SKIPPED";
			save("SKIPPED", reason, 0, 0);
		}

		/**
		 * @return 仅允许当前领取者更新数据库中的运行状态
		 */
		boolean save(String status, String message, int failures, int delay) {
			boolean saved = automationQueueService.checkpoint(this.work.lease(), new AutomationProgressDTO(status,
					message, this.function, this.action, this.notification, failures, delay));
			if (!saved)
				ExecutionTracer.failed("AUTOMATION_LEASE_LOST");
			if (saved && !"RUNNING".equals(status) && !"PENDING".equals(status))
				LOG.info("自动化运行结论 ruleId={} runId={} status={}", this.work.run().ruleId(), this.work.run().id(),
						status);
			return saved;
		}

	}

}
