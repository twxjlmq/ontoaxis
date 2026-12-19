package io.ontoaxis.automation.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.security.AutomationExecutionAccess;
import io.ontoaxis.basic.service.NotificationService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.SavedObjectSetReader;

import org.springframework.stereotype.Service;

/**
 * 自动化效果按规则固定的版本和执行身份调用各模块公开入口。运行标识同时用于动作和通知去重。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationEffectService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationEffectService.class);

	private static final Set<String> LINK_PARAMETERS = Set.of("$targetId", "$targetVersion");

	private static final Set<String> UNLINK_PARAMETERS = Set.of("$targetId", "$targetVersion", "$linkId",
			"$linkVersion");

	private static final Set<String> LIVE_EVENTS = Set.of("CREATE", "UPDATE", "RESTORE");

	static final Pattern ALL_OBJECTS = Pattern.compile("\\$all\\.[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

	private final AutomationExecutionAccess automationExecutionAccess;

	private final FunctionRegistry functionRegistry;

	private final ActionExecutionService actionExecutionService;

	private final NotificationService notificationService;

	private final SavedObjectSetReader savedObjectSetReader;

	/**
	 * @param automationExecutionAccess 请求和后台的执行授权
	 * @param functionRegistry 固定版本的函数调用入口
	 * @param actionExecutionService 对象动作及审核入口
	 * @param notificationService 本人的站内消息
	 * @param savedObjectSetReader 固定集合版本
	 */
	public AutomationEffectService(AutomationExecutionAccess automationExecutionAccess,
			FunctionRegistry functionRegistry, ActionExecutionService actionExecutionService,
			NotificationService notificationService, SavedObjectSetReader savedObjectSetReader) {
		this.savedObjectSetReader = savedObjectSetReader;
		this.automationExecutionAccess = automationExecutionAccess;
		this.functionRegistry = functionRegistry;
		this.actionExecutionService = actionExecutionService;
		this.notificationService = notificationService;
	}

	/**
	 * @param actor 规则负责人
	 * @param definition 将要运行的规则
	 */
	public void authorize(AuthenticatedIdentity actor, AutomationDefinitionDTO definition) {
		this.automationExecutionAccess.authorize(actor, definition);
	}

	/**
	 * @param actor 已核验授权的发布人
	 * @param setId 计划引用的已保存集合
	 */
	void reserve(AuthenticatedIdentity actor, String setId) {
		this.savedObjectSetReader.reserve(actor, setId);
	}

	/**
	 * @param actor 固定的执行人
	 * @param definition 当前运行对应的规则版本
	 * @return 经身份目录复核的当前身份
	 */
	public AuthenticatedIdentity authorizeWorker(AuthenticatedIdentity actor, AutomationDefinitionDTO definition) {
		var current = this.automationExecutionAccess.authorizeWorker(actor, definition);
		if (definition.usesSavedSet())
			scope(current, definition);
		return current;
	}

	/**
	 * @param actor 规则负责人
	 * @param definition 触发时的定义
	 * @param actionRequestId 已确认待审的动作请求标识
	 * @return 对象侧的审批执行状态
	 */
	public String pendingStatus(AuthenticatedIdentity actor, AutomationDefinitionDTO definition,
			String actionRequestId) {
		return this.actionExecutionService.approvalStatus(actor, definition.actionId(), definition.actionVersion(),
				actionRequestId);
	}

	/**
	 * 发布和预览时检查参数来源及目标签名。动态输入值在实际调用时由所属模块校验。
	 * @param actor 规则负责人
	 * @param definition 待发布或预览的定义
	 */
	public void validate(AuthenticatedIdentity actor, AutomationDefinitionDTO definition) {
		boolean function = !definition.functionId().isEmpty();
		boolean action = !definition.actionId().isEmpty();
		String notification = definition.notification();
		if (!function && !action && notification.isBlank())
			throw invalid("至少选择一个效果");
		if (!notification.isEmpty()
				&& (notification.isBlank() || notification.length() > 300 || notification.indexOf(0) >= 0))
			throw invalid("请填写不超过 300 字的通知正文");
		if (function) {
			Map<String, String> constants = constants(definition.inputs(), definition, false);
			Map<String, String> types = new LinkedHashMap<>();
			definition.inputs().forEach((name, value) -> {
				if (AutomationDefinitionDTO.isSetBinding(value))
					types.put(name, setType(definition, value));
			});
			String output = this.functionRegistry.validateInputs(actor, definition.functionId(),
					definition.functionRelease(), definition.inputs().keySet(), constants, types);
			if (definition.requireTrue() && !"BOOLEAN".equals(output))
				throw invalid("只有布尔返回值可作为后续效果的条件");
		}
		else if (definition.requireTrue() || definition.functionRelease() != 0 || !definition.inputs().isEmpty())
			throw invalid("未选择函数时不能绑定函数输入、版本或返回条件");
		if (action) {
			ActionDefinitionDTO target = this.actionExecutionService.requireDefinition(actor, definition.actionId(),
					definition.actionVersion());
			checkAction(definition, target);
			Map<String, String> constants = constants(definition.parameters(), definition, true);
			if (isRelation(target)) {
				// 动态值待实际事件发生后校验，常量在发布前即拒绝非法标识和版本。
				constants.forEach((key, value) -> {
					if (key.endsWith("Id"))
						relationId(value);
					else
						relationVersion(value);
				});
				return;
			}
			if (!target.parameters().containsAll(definition.parameters().keySet()))
				throw invalid("请检查动作的参数名称");
			for (String name : target.required()) {
				if ((constants.containsKey(name) && constants.get(name).isBlank())
						|| (!definition.parameters().containsKey(name)
								&& target.defaults().getOrDefault(name, "").isBlank()))
					throw invalid("请提供动作的全部必填参数");
			}
		}
		else if (definition.actionVersion() != 0 || !definition.parameters().isEmpty())
			throw invalid("未选择动作时不能绑定动作版本或参数");
	}

	/**
	 * @param actor 规则负责人
	 * @param definition 规则定义
	 * @param event 已提交事件
	 * @return 固定版本的计算结果
	 */
	public String compute(AuthenticatedIdentity actor, AutomationDefinitionDTO definition, AutomationEventDTO event) {
		Map<String, ObjectQueryDTO> queries = new LinkedHashMap<>();
		definition.inputs().forEach((name, value) -> {
			if (AutomationDefinitionDTO.isSetBinding(value))
				queries.put(name, setQuery(actor, definition, value, event));
		});
		LOG.debug("自动化调用函数 functionId={} release={} position={} objectSets={}", definition.functionId(),
				definition.functionRelease(), event.position(), queries.size());
		return this.functionRegistry
			.execute(actor, definition.functionId(), definition.functionRelease(),
					bind(definition.inputs(), event, null), LogicCaller.AUTOMATION, queries)
			.value();
	}

	/**
	 * @param definition 包含触发器的规则定义
	 * @param value 未转义的集合表达式
	 * @return 与固定函数签名核对的对象类型
	 */
	private String setType(AutomationDefinitionDTO definition, String value) {
		if (ALL_OBJECTS.matcher(value).matches())
			return value.substring("$all.".length());
		if (("$set".equals(value) && "OBJECT_SET".equals(definition.triggerType()))
				|| ("$object".equals(value) && ("OBJECT".equals(definition.triggerType()) || definition.perMember()))) {
			if (!definition.sourceId().isBlank())
				return definition.sourceId();
		}
		LOG.debug("自动化集合参数来源无效 triggerType={} functionId={} release={}", definition.triggerType(),
				definition.functionId(), definition.functionRelease());
		throw invalid("对象集合来源与触发条件不匹配，请重新选择");
	}

	/**
	 * 已保存集合始终读取发布时固定的版本，不允许退回整类对象。
	 * @param actor 执行人
	 * @param rule 集合规则
	 * @return 触发和函数共用的范围
	 */
	ObjectQueryDTO scope(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		if (!rule.usesSavedSet())
			return new ObjectQueryDTO("", rule.setFilters(), "", false, 1, 1);
		var schedule = rule.schedule();
		if (schedule.setVersion() < 1 || !"OBJECT_SET".equals(rule.triggerType()) || !"ALWAYS".equals(rule.operator())
				|| !rule.field().isEmpty() || !rule.expected().isEmpty())
			throw invalid("请选择已有集合的固定版本，不能混用其他条件");
		var set = this.savedObjectSetReader.detail(actor, schedule.setId(), schedule.setVersion());
		if (!set.summary().typeId().equalsIgnoreCase(rule.sourceId())
				|| set.summary().version() != schedule.setVersion())
			throw invalid("集合的对象类型或版本与规则不匹配");
		return set.query();
	}

	/**
	 * 使用执行时的可见范围，不持久化明细。触发时的取样数量只供 $count 使用。
	 * @param actor 当前执行人
	 * @param definition 已按函数签名校验的固定规则
	 * @param value 未转义的集合表达式
	 * @param event 当前事件，单对象范围只接受服务端提供的实例标识
	 * @return 按分页前完整范围统计的查询条件
	 */
	private ObjectQueryDTO setQuery(AuthenticatedIdentity actor, AutomationDefinitionDTO definition, String value,
			AutomationEventDTO event) {
		setType(definition, value);
		if ("$object".equals(value)) {
			if (event.id() == null || event.id().isBlank())
				throw invalid("事件缺少对象标识");
			ObjectSetStepDTO scope = new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), List.of(event.id()));
			return new ObjectQueryDTO("", List.of(), "", false, 1, 1, List.of(scope), "");
		}
		return "$set".equals(value) ? scope(actor, definition) : new ObjectQueryDTO("", List.of(), "", false, 1, 1);
	}

	/**
	 * @param actor 规则负责人
	 * @param definition 规则定义
	 * @param event 已提交事件
	 * @param result 函数返回值
	 * @param actionRequestId 独立的动作请求幂等标识
	 * @param preview 仅预检，不产生动作或审核单
	 * @return 动作执行或审核状态
	 */
	public String submit(AuthenticatedIdentity actor, AutomationDefinitionDTO definition, AutomationEventDTO event,
			String result, String actionRequestId, boolean preview) {
		ActionRequestDTO request = actionRequest(actor, definition, event, result, actionRequestId, event.version());
		if (preview) {
			this.actionExecutionService.preview(actor, definition.actionId(), request);
			return "SUCCEEDED";
		}
		return this.actionExecutionService.submitAutomated(actor, definition.actionId(), request).status();
	}

	/**
	 * @return 等待审批期间仅查原请求。连续修改同一对象时使用上一步写入的版本。
	 */
	ActionRunDTO action(AuthenticatedIdentity actor, AutomationDefinitionDTO definition, AutomationEventDTO event,
			String requestId, long targetVersion, boolean pending) {
		if (pending)
			return this.actionExecutionService.automatedRun(actor, definition.actionId(), definition.actionVersion(),
					requestId);
		var request = actionRequest(actor, definition, event, "", requestId, targetVersion);
		return this.actionExecutionService.submitAutomated(actor, definition.actionId(), request);
	}

	/**
	 * @return 动作参数按原始事件解析，乐观锁版本独立传递
	 */
	private ActionRequestDTO actionRequest(AuthenticatedIdentity actor, AutomationDefinitionDTO definition,
			AutomationEventDTO event, String result, String actionRequestId, long targetVersion) {
		String id = definition.actionId();
		ActionDefinitionDTO action = this.actionExecutionService.publishedDefinition(actor, id,
				definition.actionVersion());
		checkAction(definition, action);
		boolean create = "CREATE".equals(action.effect());
		if (!create && !LIVE_EVENTS.contains(event.kind()) && !Set.of("SET_ENTER", "SET_EACH").contains(event.kind()))
			throw invalid("已删除或待删除的对象不能作为动作目标");
		Map<String, String> values = bind(definition.parameters(), event, result);
		boolean relation = isRelation(action);
		boolean unlink = "UNLINK".equals(action.effect());
		ActionRequestDTO request = new ActionRequestDTO(actionRequestId, definition.actionVersion(),
				create ? "" : event.id(), create ? 0 : targetVersion,
				relation ? relationId(values.get("$targetId")) : "",
				relation ? relationVersion(values.get("$targetVersion")) : 0,
				unlink ? relationId(values.get("$linkId")) : "",
				unlink ? relationVersion(values.get("$linkVersion")) : 0, relation ? Map.of() : values);
		LOG.debug("准备自动化动作 actionId={} actionRequestId={}", id, actionRequestId);
		return request;
	}

	/**
	 * @param actor 规则负责人
	 * @param definition 规则定义
	 * @param runId 运行幂等标识
	 * @return 已发送或按偏好跳过
	 */
	public String notifyOwner(AuthenticatedIdentity actor, AutomationDefinitionDTO definition, String runId) {
		return this.notificationService.notifyAutomationOwner(actor, runId, definition.notification()) ? "SENT"
				: "SKIPPED";
	}

	/**
	 * @param definition 固定版本和作用范围的规则
	 * @param action 事件绑定的动作版本
	 */
	private void checkAction(AutomationDefinitionDTO definition, ActionDefinitionDTO action) {
		if ("CREATE".equals(action.effect()))
			return;
		if (isRelation(action)) {
			Set<String> keys = "LINK".equals(action.effect()) ? LINK_PARAMETERS : UNLINK_PARAMETERS;
			if (!keys.equals(definition.parameters().keySet()))
				throw invalid("关联动作必须提供目标对象标识和版本，解除关联时还需提供关联标识和版本");
			for (String value : definition.parameters().values())
				if (value.startsWith("$") && (!value.startsWith("$field.") || value.substring(7).isBlank()))
					throw invalid("关联标识和版本只能绑定常量或事件属性");
		}
		else if (!Set.of("EDIT", "DELETE").contains(action.effect()))
			throw invalid("不支持的自动化动作");
		boolean member = definition.perMember() && Set.of("EACH", "ENTER").contains(definition.schedule().memberMode());
		boolean live = "OBJECT".equals(definition.triggerType()) && LIVE_EVENTS.contains(definition.eventKind());
		if ((!live && !member) || !action.typeId().equalsIgnoreCase(definition.sourceId()))
			throw invalid("编辑、删除和关联动作仅适用于同类型的有效对象事件或当前集合成员");
	}

	private boolean isRelation(ActionDefinitionDTO action) {
		return "LINK".equals(action.effect()) || "UNLINK".equals(action.effect());
	}

	/** 目标、关联标识按动作入口的 UUID 规则处理，不依赖隐式转换。 */
	private String relationId(String value) {
		try {
			return UuidIdentifier.normalize(value);
		}
		catch (BusinessException ex) {
			throw new BusinessException(422, "AUTOMATION_EFFECT_INVALID", "目标对象或关联标识必须为 UUID", ex);
		}
	}

	/** 显式版本不可为空，禁止回退到最新版本覆盖并发变更。 */
	private long relationVersion(String value) {
		if (!value.matches("[1-9][0-9]{0,18}"))
			throw invalid("目标对象或关联版本必须为正整数");
		try {
			return Long.parseLong(value);
		}
		catch (NumberFormatException ex) {
			throw new BusinessException(422, "AUTOMATION_EFFECT_INVALID", "目标对象或关联版本超出范围", ex);
		}
	}

	/**
	 * @param bindings 参数绑定
	 * @param definition 待发布的规则
	 * @param action 是否允许引用函数结果
	 * @return 解除转义后的常量子集
	 */
	Map<String, String> constants(Map<String, String> bindings, AutomationDefinitionDTO definition, boolean action) {
		Map<String, String> values = new LinkedHashMap<>();
		bindings.forEach((key, value) -> {
			if (value.indexOf(0) >= 0)
				throw invalid("参数不能包含空字符");
			if (value.startsWith("$") && !value.startsWith("$$")) {
				if (!action && AutomationDefinitionDTO.isSetBinding(value))
					return;
				if ("$id".equals(value) || "$version".equals(value)
						|| (value.startsWith("$step.")
								&& (definition.includes("FUNCTION") || definition.includes("AGENT")))
						|| ("$time".equals(value) && definition.schedule() != null) || ("$count".equals(value)
								&& "OBJECT_SET".equals(definition.triggerType()) && !definition.perMember()))
					return;
				if ("$result".equals(value) && action && !definition.functionId().isEmpty())
					return;
				if (value.startsWith("$field.") && !value.substring(7).isBlank()
						&& ("OBJECT".equals(definition.triggerType()) || definition.perMember()))
					return;
				throw invalid("不支持此参数来源，文本中的起始美元符号请写为两个美元符号");
			}
			String literal = literal(value);
			if (action && literal.length() > 4000)
				throw invalid("动作参数最多 4000 字符");
			values.put(key, literal);
		});
		return values;
	}

	/**
	 * 按完整值匹配，不展开动态值中可能出现的表达式。
	 * @param bindings 发布时验证的绑定
	 * @param event 当前事件
	 * @param result 可选的函数结果
	 * @return 已解析参数
	 */
	Map<String, String> bind(Map<String, String> bindings, AutomationEventDTO event, String result) {
		Map<String, String> values = new LinkedHashMap<>();
		bindings.forEach((name, expression) -> {
			if (AutomationDefinitionDTO.isSetBinding(expression)) {
				if (result != null)
					throw invalid("动作参数不能接收对象集合");
				return;
			}
			String value = switch (expression) {
				case "$id" -> event.id();
				case "$time" ->
					event.kind().startsWith("SET_") ? java.time.Instant.ofEpochSecond(event.position() * 60).toString()
							: event.fields().get("time");
				case "$count" -> event.fields().get("count");
				case "$version" -> Long.toString(event.version());
				case "$result" -> result;
				default -> expression.startsWith("$field.") ? event.fields().get(expression.substring(7))
						: literal(expression);
			};
			if (value == null)
				throw invalid("事件缺少需要绑定的属性或函数没有返回结果");
			if (value.length() > (result == null ? 8192 : 4000))
				throw invalid("解析后的参数长度超限");
			values.put(name, value);
		});
		return values;
	}

	/**
	 * @param value 绑定文字
	 * @return 去掉起始转义符后的值
	 */
	private String literal(String value) {
		return value.startsWith("$$") ? value.substring(1) : value;
	}

	/**
	 * @param message 固定的校验提示
	 * @return 可定位的绑定异常
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(422, "AUTOMATION_EFFECT_INVALID", message);
	}

}
