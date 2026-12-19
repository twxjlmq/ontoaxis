package io.ontoaxis.automation.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.config.AutomationProperties;
import io.ontoaxis.automation.security.AutomationExecutionAccess;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationPreviewDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.dto.DatasetQualityEventDTO;
import io.ontoaxis.core.service.DatasetPublicationReader;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.object.service.ObjectSetReader;

import org.springframework.stereotype.Service;

/**
 * 解析触发条件及只读事件输入，试算和后台运行共享同一条件判定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationTriggerService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationTriggerService.class);

	private static final Set<String> OBJECT_EVENTS = Set.of("ANY", "CREATE", "UPDATE", "DELETE", "MISSING", "RESTORE");

	/** 时间事件没有业务主键，按规则和纪元分钟区分各次运行。 */
	private static final String TIME_EVENT_ID = "8cbe8e91-f0b2-41ab-a397-c6e5ab08c246";

	private final ObjectEventFeed objectEventFeed;

	private final ObjectSetReader objectSetReader;

	private final DatasetPublicationReader datasetPublicationReader;

	private final AutomationEffectService automationEffectService;

	private final AutomationPlanService automationPlanService;

	private final AutomationProperties automationProperties;

	private final AutomationExecutionAccess automationExecutionAccess;

	/**
	 * @param objectEventFeed 对象事件读取
	 * @param objectSetReader 可见对象集合计数
	 * @param datasetPublicationReader 数据集发布序列
	 * @param automationEffectService 执行授权
	 * @param automationPlanService 效果编排和预检
	 * @param automationProperties 逐对象采样上限
	 * @param automationExecutionAccess 调度时复核本地权限
	 */
	public AutomationTriggerService(ObjectEventFeed objectEventFeed, ObjectSetReader objectSetReader,
			DatasetPublicationReader datasetPublicationReader, AutomationEffectService automationEffectService,
			AutomationPlanService automationPlanService, AutomationProperties automationProperties,
			AutomationExecutionAccess automationExecutionAccess) {
		this.automationExecutionAccess = automationExecutionAccess;
		this.automationProperties = automationProperties;
		this.objectEventFeed = objectEventFeed;
		this.objectSetReader = objectSetReader;
		this.datasetPublicationReader = datasetPublicationReader;
		this.automationEffectService = automationEffectService;
		this.automationPlanService = automationPlanService;
	}

	/**
	 * @param actor 规则执行人
	 * @param rule 已保存的草稿
	 * @return 校验通过后的消费起点
	 */
	public long activate(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		return validate(actor, rule, true);
	}

	/**
	 * 先检查当前人的执行及集合权限。发布时锁定引用，避免验证期间集合被删除。
	 * @param actor 规则执行人
	 * @param rule 已保存的草稿
	 * @param publishing 发布时为真，预览不加锁
	 * @return 校验通过后的消费起点
	 */
	private long validate(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, boolean publishing) {
		this.automationEffectService.authorize(actor, rule);
		if (publishing && rule.usesSavedSet())
			this.automationEffectService.reserve(actor, rule.schedule().setId());
		Set<String> fields = scheduled(rule) ? validateSchedule(actor, rule) : validateSource(actor, rule);
		if (publishing && rule.includes("AGENT"))
			this.automationPlanService.reserveAgents(actor, rule);
		this.automationPlanService.validate(actor, rule, fields);
		return head(actor, rule);
	}

	/**
	 * @param actor 规则执行人
	 * @param rule 定时或集合规则
	 * @return 只有逐对象触发可绑定成员属性
	 */
	private Set<String> validateSchedule(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		AutomationSchedule.validate(rule.schedule());
		var schedule = rule.schedule();
		if ((!rule.usesSavedSet() && schedule.setVersion() != 0) || !rule.triggerType().equals(rule.eventKind()))
			throw invalid("请检查时间计划的触发方式");
		if ("TIME".equals(rule.triggerType())) {
			if (rule.usesSavedSet() || !"COUNT".equals(schedule.memberMode()) || !rule.sourceId().isEmpty()
					|| !"ALWAYS".equals(rule.operator()) || !"EVERY".equals(rule.matchMode()))
				throw invalid("定时触发不支持指定来源或附加事件条件");
		}
		else {
			if (rule.sourceId().isBlank() || !Set.of("EVERY", "ENTER").contains(rule.matchMode()))
				throw invalid("请选择集合的对象类型及触发方式");
			if (rule.usesSavedSet())
				this.automationEffectService.scope(actor, rule);
			else
				this.objectSetReader.validateFilters(actor, rule.sourceId(), rule.setFilters());
			if (rule.perMember()) {
				if (!Set.of("EACH", "ENTER", "EXIT").contains(schedule.memberMode())
						|| !"EVERY".equals(rule.matchMode()) || schedule.threshold() != 0
						|| !"GTE".equals(schedule.thresholdOperator()))
					throw invalid("逐对象触发不能设置数量阈值或额外的进入条件");
				return this.objectEventFeed.properties(actor, rule.sourceId());
			}
		}
		return Set.of();
	}

	/**
	 * @param actor 规则执行人
	 * @param rule 对象变更或数据集发布规则
	 * @return 单个事件可用于参数绑定的属性
	 */
	private Set<String> validateSource(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		boolean object = "OBJECT".equals(rule.triggerType());
		boolean always = "ALWAYS".equals(rule.operator());
		if (rule.schedule() != null || (!object && !"DATASET".equals(rule.triggerType())) || rule.sourceId().isBlank()
				|| (object ? !OBJECT_EVENTS.contains(rule.eventKind())
						: !Set.of("PUBLISH", "QUALITY").contains(rule.eventKind()))
				|| (!object && !always) || (always && !"EVERY".equals(rule.matchMode()))) {
			throw invalid("请检查事件来源、事件种类和触发方式");
		}
		Set<String> fields = object ? this.objectEventFeed.properties(actor, rule.sourceId()) : Set.of();
		if (object && fields.isEmpty() || !always && !fields.contains(rule.field()))
			throw invalid("请选择已发布的对象类型和有效属性");
		if (!always && !Set.of("EQ", "NE").contains(rule.operator()))
			decimal(rule.expected());
		return fields;
	}

	/**
	 * @param rule 自动化规则
	 * @return 是否使用纪元分钟作为水位
	 */
	private boolean scheduled(AutomationDefinitionDTO rule) {
		return "TIME".equals(rule.triggerType()) || "OBJECT_SET".equals(rule.triggerType());
	}

	/**
	 * @return 可安全推进的已提交水位
	 */
	long head(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		if (scheduled(rule))
			return Instant.now().getEpochSecond() / 60;
		if ("QUALITY".equals(rule.eventKind()))
			return this.datasetPublicationReader.qualityHead(actor, rule.sourceId());
		return "DATASET".equals(rule.triggerType()) ? this.datasetPublicationReader.latest(actor, rule.sourceId())
				: this.objectEventFeed.head(actor, rule.sourceId());
	}

	/**
	 * @return 事件标识和版本，不读取任何业务属性
	 */
	List<AutomationEventDTO> events(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, long cursor, long head,
			int limit, boolean latest) {
		if (scheduled(rule)) {
			return AutomationSchedule.due(rule.schedule(), cursor, head)
				.stream()
				.limit(limit)
				.mapToObj(minute -> scheduledEvent(rule, minute, Map.of()))
				.toList();
		}
		if ("DATASET".equals(rule.triggerType())) {
			if (head <= 0 || head <= cursor)
				return List.of();
			if ("QUALITY".equals(rule.eventKind())) {
				long after = latest ? head - 1 : cursor;
				var events = this.datasetPublicationReader.qualityEvents(actor, rule.sourceId(), after, head, limit);
				long previous = after;
				for (var event : events) {
					if (event.position() != ++previous)
						throw invalid("质量事件位置不连续");
				}
				if (events.size() != Math.min(limit, head - after))
					throw invalid("质量事件不可访问");
				return events.stream().map(this::quality).toList();
			}
			return LongStream.rangeClosed(latest ? head : cursor + 1, head)
				.limit(limit)
				.mapToObj(version -> new AutomationEventDTO(version, rule.sourceId(), version, "PUBLISH", Map.of(),
						Map.of(), null))
				.toList();
		}
		return this.objectEventFeed.positions(actor, rule.sourceId(), rule.eventKind(), cursor, limit, latest)
			.stream()
			.filter(event -> event.position() <= head)
			.map(event -> new AutomationEventDTO(event.position(), event.id(), event.version(), event.kind(), Map.of(),
					Map.of(), event.actionRequestId(), event.source()))
			.toList();
	}

	/**
	 * @param event 数据集检查报告
	 * @return 以读取标识和原修订定位的异常事件
	 */
	private AutomationEventDTO quality(DatasetQualityEventDTO event) {
		return new AutomationEventDTO(event.position(), event.runId(), event.revision(), "QUALITY", Map.of(), Map.of(),
				null);
	}

	/**
	 * @return 仅在执行权限复核后读取原始事件属性
	 */
	AutomationEventDTO snapshot(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, long position) {
		return snapshot(actor, rule, position, null);
	}

	/**
	 * @param actor 当前授权的执行人
	 * @param rule 触发规则
	 * @param position 事件位置
	 * @param previousSample 该次运行已经持久化的集合计数，首次执行时为空
	 * @return 重新校验访问范围后的快照，审批恢复或重试沿用首次取样结果
	 */
	AutomationEventDTO snapshot(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, long position,
			Long previousSample) {
		if (scheduled(rule)) {
			String time = Instant.ofEpochSecond(position * 60).toString();
			if ("TIME".equals(rule.triggerType()))
				return scheduledEvent(rule, position, Map.of("time", time));
			long count;
			if (previousSample == null || this.objectEventFeed.restrictedHistory(actor, rule.sourceId())) {
				count = rule.usesSavedSet()
						? this.objectSetReader.countQuery(actor, rule.sourceId(),
								this.automationEffectService.scope(actor, rule))
						: this.objectSetReader.count(actor, rule.sourceId(), rule.setFilters());
				if (previousSample != null && previousSample.longValue() != count)
					throw new BusinessException(403, "AUTOMATION_COUNT_CHANGED", "当前可见对象数量与原取样不一致，请重新发起运行");
			}
			else {
				if (rule.usesSavedSet())
					this.automationEffectService.scope(actor, rule);
				else
					this.objectSetReader.validateFilters(actor, rule.sourceId(), rule.setFilters());
				count = previousSample;
			}
			return scheduledEvent(rule, position, Map.of("time", time, "count", Long.toString(count)));
		}
		if ("DATASET".equals(rule.triggerType())) {
			if ("QUALITY".equals(rule.eventKind()))
				return quality(this.datasetPublicationReader.qualityEvent(actor, rule.sourceId(), position));
			if (head(actor, rule) < position)
				throw invalid("数据集版本不可访问");
			return new AutomationEventDTO(position, rule.sourceId(), position, "PUBLISH", Map.of(), Map.of(), null);
		}
		if (!rule.steps().isEmpty())
			AutomationPlanService.requireVisible(rule, this.objectEventFeed.properties(actor, rule.sourceId()));
		var change = this.objectEventFeed.change(actor, rule.sourceId(), position);
		return new AutomationEventDTO(position, change.id(), change.version(), change.kind(), change.fields(),
				change.previous(), change.actionRequestId(), change.source());
	}

	/**
	 * @param rule 计划规则
	 * @param minute 到期的纪元分钟
	 * @param fields 取样结果，入队时为空
	 * @return 由同一计划时间推导的稳定事件
	 */
	private AutomationEventDTO scheduledEvent(AutomationDefinitionDTO rule, long minute, Map<String, String> fields) {
		String id = "TIME".equals(rule.triggerType()) ? TIME_EVENT_ID : rule.sourceId();
		return new AutomationEventDTO(minute, id, minute, rule.triggerType(), fields, Map.of(), null);
	}

	/**
	 * 读取一致性快照。采样失败时外层仍可独立延迟下次轮询，不推进水位。
	 * @param actor 规则负责人
	 * @param rule 固定发布定义
	 * @return 经过本次授权的全量标识及版本
	 */
	@Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
	public Map<String, Long> sample(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		this.automationExecutionAccess.authorizeSampling(actor, rule);
		return members(actor, rule);
	}

	/**
	 * @param actor 当前执行人
	 * @param rule 逐对象规则
	 * @return 全量成员与当前版本；拒绝超限，不以部分成员判定退出
	 */
	Map<String, Long> members(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		return this.objectSetReader.members(actor, rule.sourceId(), this.automationEffectService.scope(actor, rule),
				this.automationProperties.memberLimit());
	}

	/**
	 * @param actor 当前执行人
	 * @param rule 逐对象规则
	 * @param minute 计划位置
	 * @param id 目标成员
	 * @param version 成员采样版本
	 * @return 复核可见字段后的固定版本快照
	 */
	AutomationEventDTO member(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, long minute, String id,
			long version) {
		AutomationPlanService.requireVisible(rule, this.objectEventFeed.properties(actor, rule.sourceId()));
		var fields = this.objectEventFeed.sampledFields(actor, rule.sourceId(), id, version);
		return new AutomationEventDTO(minute, id, version, "SET_" + rule.schedule().memberMode(), fields, Map.of(),
				null);
	}

	/**
	 * @return 最近同类事件的条件判断、函数值和动作预检结论
	 */
	public AutomationPreviewDTO preview(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		long head = validate(actor, rule, false);
		if (rule.perMember()) {
			var sample = members(actor, rule);
			if (sample.isEmpty())
				return new AutomationPreviewDTO(false, "当前没有可供预览的成员", "", "", 0, "");
			var first = sample.entrySet().iterator().next();
			return this.automationPlanService.preview(actor, rule,
					member(actor, rule, head, first.getKey(), first.getValue()));
		}
		long position = head;
		if (!scheduled(rule)) {
			var recent = events(actor, rule, 0, head, 1, true);
			if (recent.isEmpty())
				return new AutomationPreviewDTO(false, "暂无可供测试的同类事件", "", "", 0, "");
			position = recent.getFirst().position();
		}
		var event = snapshot(actor, rule, position);
		boolean matched = matches(rule, event);
		LOG.debug("自动化预检条件判定 kind={} eventVersion={} matched={}", event.kind(), event.version(), matched);
		return matched ? this.automationPlanService.preview(actor, rule, event)
				: new AutomationPreviewDTO(false, "条件未满足，后续效果将跳过", event.kind(), event.id(), event.version(), "");
	}

	/**
	 * @return 每次满足或首次进入条件时触发，缺失属性视为不满足
	 */
	boolean matches(AutomationDefinitionDTO rule, AutomationEventDTO event) {
		if (rule.perMember())
			return ("SET_" + rule.schedule().memberMode()).equals(event.kind());
		return test(rule, event.fields()) && (!"ENTER".equals(rule.matchMode()) || !test(rule, event.previous()));
	}

	/**
	 * @return 指定属性快照是否满足条件
	 */
	private boolean test(AutomationDefinitionDTO rule, Map<String, String> fields) {
		if ("OBJECT_SET".equals(rule.triggerType())) {
			String count = fields.get("count");
			return count != null && compare(rule.schedule().thresholdOperator(),
					Long.compare(Long.parseLong(count), rule.schedule().threshold()));
		}
		if ("ALWAYS".equals(rule.operator()))
			return true;
		String value = fields.get(rule.field());
		if (value == null)
			return false;
		return switch (rule.operator()) {
			case "EQ" -> value.equals(rule.expected());
			case "NE" -> !value.equals(rule.expected());
			default -> compare(rule.operator(), decimal(value).compareTo(decimal(rule.expected())));
		};
	}

	/**
	 * @param operator 条件运算符
	 * @param comparison 实际值与期望值的比较结果
	 * @return 是否满足比较条件
	 */
	private boolean compare(String operator, int comparison) {
		return switch (operator) {
			case "EQ" -> comparison == 0;
			case "NE" -> comparison != 0;
			case "GT" -> comparison > 0;
			case "GTE" -> comparison >= 0;
			case "LT" -> comparison < 0;
			case "LTE" -> comparison <= 0;
			default -> throw invalid("不支持的条件运算");
		};
	}

	/**
	 * @return 有界十进制条件值
	 */
	private BigDecimal decimal(String value) {
		if (!value.matches("-?[0-9]{1,64}(?:[.][0-9]{1,32})?"))
			throw invalid("比较条件需要有效数字");
		return new BigDecimal(value);
	}

	/**
	 * @return 不回显业务值的校验错误
	 */
	private BusinessException invalid(String message) {
		LOG.warn("自动化触发条件校验失败 reason={}", message);
		return new BusinessException(422, "AUTOMATION_CONDITION", message);
	}

}
