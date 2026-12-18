package io.ontoaxis.automation.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationPreviewDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.DatasetPublicationReader;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectFilterDTO;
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

	/**
	 * @param objectEventFeed 对象事件读取
	 * @param objectSetReader 可见对象集合计数
	 * @param datasetPublicationReader 数据集发布序列
	 * @param automationEffectService 执行授权
	 * @param automationPlanService 效果编排和预检
	 */
	public AutomationTriggerService(ObjectEventFeed objectEventFeed, ObjectSetReader objectSetReader,
			DatasetPublicationReader datasetPublicationReader, AutomationEffectService automationEffectService,
			AutomationPlanService automationPlanService) {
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
		this.automationEffectService.authorize(actor, rule);
		Set<String> fields = scheduled(rule) ? validateSchedule(actor, rule) : validateSource(actor, rule);
		this.automationPlanService.validate(actor, rule, fields);
		return head(actor, rule);
	}

	/**
	 * @param actor 规则执行人
	 * @param rule 定时或集合规则
	 * @return 计划触发不提供单个对象属性
	 */
	private Set<String> validateSchedule(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		AutomationSchedule.validate(rule.schedule());
		if (!rule.triggerType().equals(rule.eventKind()))
			throw invalid("请检查时间计划的触发方式");
		if ("TIME".equals(rule.triggerType())) {
			if (!rule.sourceId().isEmpty() || !"ALWAYS".equals(rule.operator()) || !"EVERY".equals(rule.matchMode()))
				throw invalid("定时触发不支持指定来源或附加事件条件");
		}
		else {
			if (rule.sourceId().isBlank() || !Set.of("EVERY", "ENTER").contains(rule.matchMode()))
				throw invalid("请选择集合的对象类型及触发方式");
			this.objectSetReader.validateFilters(actor, rule.sourceId(), filters(rule));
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
				|| (object ? !OBJECT_EVENTS.contains(rule.eventKind()) : !"PUBLISH".equals(rule.eventKind()))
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
	 * @param rule 对象集合规则
	 * @return 全集或指定属性条件
	 */
	private List<ObjectFilterDTO> filters(AutomationDefinitionDTO rule) {
		return "ALWAYS".equals(rule.operator()) ? List.of()
				: List.of(new ObjectFilterDTO(rule.field(), rule.operator(), rule.expected()));
	}

	/**
	 * @return 可安全推进的已提交水位
	 */
	long head(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		if (scheduled(rule))
			return Instant.now().getEpochSecond() / 60;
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
					Map.of(), event.actionRequestId()))
			.toList();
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
			if (previousSample == null) {
				count = this.objectSetReader.count(actor, rule.sourceId(), filters(rule));
			}
			else {
				this.objectSetReader.validateFilters(actor, rule.sourceId(), filters(rule));
				count = previousSample;
			}
			return scheduledEvent(rule, position, Map.of("time", time, "count", Long.toString(count)));
		}
		if ("DATASET".equals(rule.triggerType())) {
			if (head(actor, rule) < position)
				throw invalid("数据集版本不可访问");
			return new AutomationEventDTO(position, rule.sourceId(), position, "PUBLISH", Map.of(), Map.of(), null);
		}
		if (!rule.steps().isEmpty())
			AutomationPlanService.requireVisible(rule, this.objectEventFeed.properties(actor, rule.sourceId()));
		var change = this.objectEventFeed.change(actor, rule.sourceId(), position);
		return new AutomationEventDTO(position, change.id(), change.version(), change.kind(), change.fields(),
				change.previous(), change.actionRequestId());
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
	 * @return 最近同类事件的条件判断、函数值和动作预检结论
	 */
	public AutomationPreviewDTO preview(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		long head = activate(actor, rule);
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
