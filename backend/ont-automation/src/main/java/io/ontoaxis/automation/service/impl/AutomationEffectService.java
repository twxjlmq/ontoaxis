package io.ontoaxis.automation.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.security.AutomationExecutionAccess;
import io.ontoaxis.basic.service.NotificationService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.service.ActionExecutionService;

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

	private static final Set<String> LIVE_EVENTS = Set.of("CREATE", "UPDATE", "RESTORE");

	private final AutomationExecutionAccess automationExecutionAccess;

	private final FunctionRegistry functionRegistry;

	private final ActionExecutionService actionExecutionService;

	private final NotificationService notificationService;

	/**
	 * @param automationExecutionAccess 请求和后台的执行授权
	 * @param functionRegistry 固定版本的函数调用入口
	 * @param actionExecutionService 对象动作及审核入口
	 * @param notificationService 本人的站内消息
	 */
	public AutomationEffectService(AutomationExecutionAccess automationExecutionAccess,
			FunctionRegistry functionRegistry, ActionExecutionService actionExecutionService,
			NotificationService notificationService) {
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
	 * @param actor 固定的执行人
	 * @param definition 当前运行对应的规则版本
	 * @return 经身份目录复核的当前身份
	 */
	public AuthenticatedIdentity authorizeWorker(AuthenticatedIdentity actor, AutomationDefinitionDTO definition) {
		return this.automationExecutionAccess.authorizeWorker(actor, definition);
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
			String output = this.functionRegistry.validateInputs(actor, definition.functionId(),
					definition.functionRelease(), definition.inputs().keySet(), constants);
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
		LOG.debug("自动化调用函数 functionId={} release={} position={}", definition.functionId(), definition.functionRelease(),
				event.position());
		return this.functionRegistry
			.execute(actor, definition.functionId(), definition.functionRelease(),
					bind(definition.inputs(), event, null), LogicCaller.AUTOMATION)
			.value();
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
		if (!create && !LIVE_EVENTS.contains(event.kind()))
			throw invalid("已删除或待删除的对象不能作为动作目标");
		ActionRequestDTO request = new ActionRequestDTO(actionRequestId, definition.actionVersion(),
				create ? "" : event.id(), create ? 0 : targetVersion, "", 0, "", 0,
				bind(definition.parameters(), event, result));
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
		if (!Set.of("EDIT", "DELETE").contains(action.effect()))
			throw invalid("自动化支持创建、编辑和删除对象动作");
		if (!"OBJECT".equals(definition.triggerType()) || !LIVE_EVENTS.contains(definition.eventKind())
				|| !action.typeId().equalsIgnoreCase(definition.sourceId()))
			throw invalid("编辑和删除动作只适用于同一对象类型的创建、更新或恢复事件");
	}

	/**
	 * @param bindings 参数绑定
	 * @param definition 待发布的规则
	 * @param action 是否允许引用函数结果
	 * @return 解除转义后的常量子集
	 */
	private Map<String, String> constants(Map<String, String> bindings, AutomationDefinitionDTO definition,
			boolean action) {
		Map<String, String> values = new LinkedHashMap<>();
		bindings.forEach((key, value) -> {
			if (value.indexOf(0) >= 0)
				throw invalid("参数不能包含空字符");
			if (value.startsWith("$") && !value.startsWith("$$")) {
				if ("$id".equals(value) || "$version".equals(value)
						|| (value.startsWith("$step.") && definition.includes("FUNCTION"))
						|| ("$time".equals(value) && definition.schedule() != null)
						|| ("$count".equals(value) && "OBJECT_SET".equals(definition.triggerType())))
					return;
				if ("$result".equals(value) && action && !definition.functionId().isEmpty())
					return;
				if (value.startsWith("$field.") && !value.substring(7).isBlank()
						&& "OBJECT".equals(definition.triggerType()))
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
	private Map<String, String> bind(Map<String, String> bindings, AutomationEventDTO event, String result) {
		Map<String, String> values = new LinkedHashMap<>();
		bindings.forEach((name, expression) -> {
			String value = switch (expression) {
				case "$id" -> event.id();
				case "$time" -> event.fields().get("time");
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
