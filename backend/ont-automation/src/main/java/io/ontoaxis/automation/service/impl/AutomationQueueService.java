package io.ontoaxis.automation.service.impl;

import java.util.Optional;
import java.util.Map;
import java.util.LinkedHashMap;
import io.ontoaxis.automation.dto.AutomationAdmissionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationStepStateDTO;
import io.ontoaxis.automation.repository.impl.JooqAutomationStepRepository;
import io.ontoaxis.automation.config.AutomationProperties;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationSubscriptionDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.springframework.transaction.annotation.Propagation;
import io.ontoaxis.automation.dto.AutomationProgressDTO;
import io.ontoaxis.automation.dto.AutomationWorkDTO;
import io.ontoaxis.automation.repository.impl.JooqAutomationQueueRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.web.task.TaskLease;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 仅使用短事务进行订阅推进、运行领取和步骤确认。外部授权及业务效果在事务外编排。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationQueueService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationQueueService.class);

	private final JooqAutomationQueueRepository jooqAutomationQueueRepository;

	private final AutomationTriggerService automationTriggerService;

	private final JooqAutomationStepRepository jooqAutomationStepRepository;

	private final AutomationProperties automationProperties;

	/** 组合事件读取和独立运行队列。 */
	public AutomationQueueService(JooqAutomationQueueRepository jooqAutomationQueueRepository,
			AutomationTriggerService automationTriggerService, AutomationProperties automationProperties,
			JooqAutomationStepRepository jooqAutomationStepRepository) {
		this.jooqAutomationStepRepository = jooqAutomationStepRepository;
		this.jooqAutomationQueueRepository = jooqAutomationQueueRepository;
		this.automationTriggerService = automationTriggerService;
		this.automationProperties = automationProperties;
	}

	/**
	 * @return 扫描的事件数，没有到期规则时返回 -1
	 */
	@Transactional
	public int collect(int remaining) {
		var subscription = this.jooqAutomationQueueRepository.subscription().orElse(null);
		if (subscription == null)
			return -1;
		var actor = subscription.actor();
		var rule = subscription.definition();
		int limit = Math.min(remaining, this.automationProperties.batchSize());
		int scanned = 0;
		long cursor = subscription.cursor();
		try {
			long head = this.automationTriggerService.head(actor, rule);
			int queued = 0;
			if (head > cursor) {
				var events = this.automationTriggerService.events(actor, rule, cursor, head, limit, false);
				scanned = events.size();
				for (var event : events)
					queued += enqueue(subscription, event);
				cursor = rule.schedule() != null || events.size() < limit ? head : events.getLast().position();
			}
			this.jooqAutomationQueueRepository.advance(subscription, cursor, this.automationProperties.pollMs());
			LOG.trace("自动化事件检查完成 ruleId={} cursor={} queued={}", subscription.id(), cursor, queued);
		}
		catch (BusinessException failure) {
			if (failure.status() != 404 && !(rule.perMember() && failure.status() < 500))
				throw failure;
			this.jooqAutomationQueueRepository.advance(subscription, cursor,
					this.automationProperties.retrySeconds() * 1000);
			LOG.warn("订阅来源不可用，保留消费位置 ruleId={} cursor={}", subscription.id(), cursor, failure);
		}
		return scanned;
	}

	/** 发布时保存切换边界之前的事件。大量积压交由调度器分批处理，避免长事务。 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void beforeSwitch(AuthenticatedIdentity actor, String id, long release, AutomationDefinitionDTO previous,
			long head) {
		long cursor = this.jooqAutomationQueueRepository.cursor(actor, id, release);
		if (cursor >= head)
			return;
		int limit = this.automationProperties.batchSize();
		var events = this.automationTriggerService.events(actor, previous, cursor, head, limit + 1, false);
		if (events.size() > limit)
			throw new BusinessException(409, "AUTOMATION_BACKLOG", "旧版本仍有事件待处理，请稍后发布");
		var subscription = new AutomationSubscriptionDTO(id, release, actor, previous, cursor);
		for (var event : events)
			enqueue(subscription, event);
	}

	/**
	 * @param actor 发布人
	 * @param id 已锁定的规则
	 * @param release 新发布序号
	 * @param rule 固定定义
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void baseline(AuthenticatedIdentity actor, String id, long release, AutomationDefinitionDTO rule) {
		if (rule.perMember()) {
			var members = this.automationTriggerService.members(actor, rule);
			if (!"EACH".equals(rule.schedule().memberMode()))
				this.jooqAutomationQueueRepository.replace(new AutomationSubscriptionDTO(id, release, actor, rule, 0),
						members);
			LOG.debug("逐对象计划发布 ruleId={} release={} members={}", id, release, members.size());
		}
	}

	/**
	 * @param subscription 当前订阅
	 * @param event 事件或计划点
	 * @return 独立运行数量
	 */
	private int enqueue(AutomationSubscriptionDTO subscription, AutomationEventDTO event) {
		var rule = subscription.definition();
		if (!rule.perMember())
			return this.jooqAutomationQueueRepository.enqueue(subscription, event);
		var current = this.automationTriggerService.sample(subscription.actor(), rule);
		String mode = rule.schedule().memberMode();
		Map<String, Long> selected = current;
		if (!"EACH".equals(mode)) {
			var previous = this.jooqAutomationQueueRepository.baseline(subscription);
			selected = difference(previous, current, "EXIT".equals(mode));
			this.jooqAutomationQueueRepository.replace(subscription, current);
		}
		return this.jooqAutomationQueueRepository.enqueueMembers(subscription, event.position(), selected);
	}

	/**
	 * @param previous 上次完整采样
	 * @param current 当前完整采样
	 * @param exiting 是否取退出成员
	 * @return 按标识判定的差集，退出时使用上次命中的版本
	 */
	static Map<String, Long> difference(Map<String, Long> previous, Map<String, Long> current, boolean exiting) {
		var result = new LinkedHashMap<>(exiting ? previous : current);
		result.keySet().removeAll((exiting ? current : previous).keySet());
		return result;
	}

	/**
	 * @return 首次触发决定及当前仍有权使用的事件上下文。重试不刷新冷却窗口，受保护集合须重新核对当前可见计数。
	 */
	@Transactional
	public AutomationAdmissionDTO admit(AuthenticatedIdentity actor, AutomationWorkDTO work) {
		var saved = this.jooqAutomationStepRepository.lock(work);
		var rule = work.definition();
		if (saved.evaluated() && !saved.admitted())
			return new AutomationAdmissionDTO(null, "首次判定未满足触发条件或处于冷却窗口");
		var event = rule.perMember()
				? this.automationTriggerService.member(actor, rule, work.position(), work.run().eventId(),
						work.run().eventVersion())
				: this.automationTriggerService.snapshot(actor, rule, work.position(), saved.count());
		if (saved.evaluated())
			return new AutomationAdmissionDTO(event, "");
		Long count = null;
		if ("OBJECT_SET".equals(rule.triggerType()) && !rule.perMember()) {
			count = Long.valueOf(event.fields().get("count"));
			if (saved.previous() != null)
				event = new AutomationEventDTO(event.position(), event.id(), event.version(), event.kind(),
						event.fields(), Map.of("count", saved.previous().toString()), null);
		}
		String reason = "";
		if (!this.automationTriggerService.matches(rule, event))
			reason = "事件未满足规则条件";
		else if (this.jooqAutomationStepRepository.cooling(work.run().ruleId(), rule.cooldownSeconds(),
				rule.perMember() ? event.id() : null))
			reason = "规则冷却窗口内，跳过本次触发";
		this.jooqAutomationStepRepository.evaluate(work.run().id(), reason.isEmpty(), count);
		if (reason.isEmpty() && !rule.steps().isEmpty())
			this.jooqAutomationStepRepository.initialize(work.run().id());
		LOG.debug("自动化首次判断 runId={} trigger={} admitted={}", work.run().id(), rule.triggerType(), reason.isEmpty());
		return new AutomationAdmissionDTO(event, reason);
	}

	/**
	 * @return 在同一事务保存检查点与步骤结果，过期执行者不能覆盖新状态
	 */
	@Transactional
	public boolean checkpointStep(TaskLease lease, AutomationProgressDTO progress, AutomationStepStateDTO state) {
		if (!checkpoint(lease, progress))
			return false;
		if (state != null)
			this.jooqAutomationStepRepository.save(lease.id(), state, progress.message());
		if ("SKIPPED".equals(progress.status()) || "SUCCEEDED".equals(progress.status()))
			this.jooqAutomationStepRepository.finish(lease.id());
		return true;
	}

	/**
	 * @return 一次短事务领取的持久运行
	 */
	@Transactional
	public Optional<AutomationWorkDTO> claim() {
		return this.jooqAutomationQueueRepository.claim();
	}

	/**
	 * @return 写入进度或因失去租约拒绝提交
	 */
	@Transactional
	public boolean checkpoint(TaskLease lease, AutomationProgressDTO progress) {
		boolean updated = this.jooqAutomationQueueRepository.checkpoint(lease, progress);
		if (!updated)
			LOG.warn("自动化执行租约已失效 runId={} attempt={}", lease.id(), lease.fence());
		else
			LOG.debug("自动化进度 runId={} attempt={} state={}", lease.id(), lease.fence(), progress.status());
		return updated;
	}

}
