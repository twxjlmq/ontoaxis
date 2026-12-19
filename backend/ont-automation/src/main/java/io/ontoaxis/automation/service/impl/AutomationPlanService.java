package io.ontoaxis.automation.service.impl;

import io.ontoaxis.automation.service.ApprovalService;
import io.ontoaxis.automation.service.AutomationAgentGateway;
import io.ontoaxis.core.util.SafeLogger;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationPreviewDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.service.ObjectEventFeed;
import org.springframework.stereotype.Service;

/**
 * 有序效果的引用检查、条件分支、绑定和只读预检。执行与预检共用参数解析。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationPlanService {

	/** 恢复计算和审批通过时复核历史绑定，避免输出值绕过已收回的属性权限。 */
	static void requireVisible(AutomationDefinitionDTO rule, Set<String> visible) {
		boolean hiddenInput = Stream
			.concat(Stream.concat(rule.inputs().values().stream(), rule.parameters().values().stream()),
					rule.steps().stream().flatMap(step -> step.bindings().values().stream()))
			.anyMatch(value -> value.startsWith("$field.") && !visible.contains(value.substring(7)));
		if (visible.isEmpty() || hiddenInput || (!"ALWAYS".equals(rule.operator()) && !visible.contains(rule.field())))
			throw new BusinessException(403, "AUTOMATION_SOURCE_DENIED", "自动化引用的对象类型或属性已不可用");
	}

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationPlanService.class);

	private final AutomationAgentGateway automationAgentGateway;

	private final AutomationEffectService automationEffectService;

	private final ApprovalService approvalService;

	private final ObjectEventFeed objectEventFeed;

	/**
	 * @param automationEffectService 普通效果与参数绑定
	 * @param approvalService 审批人校验
	 * @param automationAgentGateway 只读助手函数
	 * @param objectEventFeed 外发前复核对象属性可见范围
	 */
	public AutomationPlanService(AutomationEffectService automationEffectService, ApprovalService approvalService,
			AutomationAgentGateway automationAgentGateway, ObjectEventFeed objectEventFeed) {
		this.objectEventFeed = objectEventFeed;
		this.automationAgentGateway = automationAgentGateway;
		this.automationEffectService = automationEffectService;
		this.approvalService = approvalService;
	}

	/**
	 * @param actor 发布人
	 * @param rule 已保存的规则
	 * @param fields 本次可绑定的对象属性
	 */
	public void validate(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, Set<String> fields) {
		if (rule.steps().isEmpty()) {
			Stream.concat(rule.inputs().values().stream(), rule.parameters().values().stream()).forEach(value -> {
				if (value.startsWith("$field.") && !fields.contains(value.substring(7)))
					throw invalid("引用的对象属性不可用");
			});
			this.automationEffectService.validate(actor, rule);
			return;
		}
		if (!rule.actionId().isEmpty() || !rule.functionId().isEmpty() || !rule.notification().isEmpty()
				|| rule.actionVersion() != 0 || rule.functionRelease() != 0 || rule.requireTrue()
				|| !rule.inputs().isEmpty() || !rule.parameters().isEmpty())
			throw invalid("请将全部效果放在步骤列表中");
		Set<String> keys = new HashSet<>();
		Set<String> functions = new HashSet<>();
		// 不允许模型直接或间接决定写入、审批或截断流程。输出可用于计算、后续问答或条件通知。
		Set<String> generated = new HashSet<>();
		for (var step : rule.steps()) {
			if (!keys.add(step.key()))
				throw invalid("步骤编码不能重复");
			if (!step.condition().isEmpty() && !functions.contains(step.condition()))
				throw invalid("分支条件只能引用前面的函数");
			validateStep(actor, rule, step, functions, fields);
			boolean dependent = generated.contains(step.condition()) || step.bindings()
				.values()
				.stream()
				.anyMatch(value -> value.startsWith("$step.") && generated.contains(value.substring(6)));
			if (dependent && ("ACTION".equals(step.kind()) || "APPROVAL".equals(step.kind()) || step.requireTrue()))
				throw invalid("助手输出不能用于动作、审批或流程中止条件");
			if ("FUNCTION".equals(step.kind()) || "AGENT".equals(step.kind())) {
				functions.add(step.key());
				if (dependent || "AGENT".equals(step.kind()))
					generated.add(step.key());
			}
		}
	}

	/**
	 * 校验隐藏参数、未声明依赖和不同类型步骤的混合配置。
	 * @param actor 负责人
	 * @param rule 自动化定义
	 * @param step 当前步骤
	 * @param functions 可供引用的前序函数
	 * @param fields 当前可见对象属性
	 */
	private void validateStep(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, AutomationStepDTO step,
			Set<String> functions, Set<String> fields) {
		boolean approval = "APPROVAL".equals(step.kind());
		boolean function = "FUNCTION".equals(step.kind());
		boolean agent = "AGENT".equals(step.kind());
		if (!agent && step.agentConfirmed())
			throw invalid("仅助手步骤可配置外发授权");
		boolean reference = function || agent || "ACTION".equals(step.kind());
		if (!reference && !approval && !"NOTIFY".equals(step.kind()))
			throw invalid("不支持的效果类型");
		if (reference && (step.refId().isBlank() || step.version() < 1))
			throw invalid("请指定函数或动作的有效版本");
		if (!reference && (!step.refId().isEmpty() || step.version() != 0 || !step.bindings().isEmpty())
				|| !function && step.requireTrue() || !approval && !step.reviewers().isEmpty()
				|| !"NOTIFY".equals(step.kind()) && !step.text().isEmpty())
			throw invalid("步骤包含无关配置");
		if (approval) {
			this.approvalService.validate(actor, step.reviewers());
			return;
		}
		for (String value : step.bindings().values()) {
			if (value.startsWith("$step.") && !functions.contains(value.substring(6)))
				throw invalid("只能引用前面的函数结果");
			if (value.equals("$count") && (!"OBJECT_SET".equals(rule.triggerType()) || rule.perMember()))
				throw invalid("只有对象集合提供数量");
			if (value.equals("$time") && rule.schedule() == null)
				throw invalid("请选择定时计划");
			if (value.startsWith("$field.") && !fields.contains(value.substring(7)))
				throw invalid("引用的对象属性不可用");
		}
		if (agent) {
			checkAgent(actor, rule, step, false);
			return;
		}
		this.automationEffectService.validate(actor, rule.effect(step, step.bindings()));
	}

	/**
	 * @param actor 发布人
	 * @param rule 即将发布的工作稿
	 */
	void reserveAgents(AuthenticatedIdentity actor, AutomationDefinitionDTO rule) {
		rule.steps()
			.stream()
			.filter(step -> "AGENT".equals(step.kind()))
			.forEach(step -> checkAgent(actor, rule, step, true));
	}

	/**
	 * @param actor 规则执行人
	 * @param rule 固定版本的自动化
	 * @param step 助手步骤
	 * @param reserve 发布时取引用锁
	 */
	void checkAgent(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, AutomationStepDTO step,
			boolean reserve) {
		if (!step.agentConfirmed())
			throw invalid("请确认无人值守时允许发送的助手版本和输入");
		var constants = automationEffectService.constants(step.bindings(), rule, false);
		if (!step.bindings().containsKey("question") || constants.getOrDefault("question", "动态").isBlank()
				|| constants.values().stream().anyMatch(value -> value.length() > 2000)
				|| step.bindings().values().stream().anyMatch(AutomationDefinitionDTO::isSetBinding))
			throw invalid("请检查助手消息及文本变量，每个输入最多 2000 个字符");
		var inputs = automationAgentGateway.inputs(actor, step.refId(), step.version(), reserve);
		for (String key : step.bindings().keySet()) {
			if (!key.equals("question") && (!key.startsWith("var.") || !inputs.contains(key.substring(4))))
				throw invalid("助手未公开此输入变量");
		}
	}

	/** 恢复时核实原助手的内部工具及外部输入。集合计算未保存行级来源，不能证明仍可用时拒绝复用。 */
	void requireReusableOutput(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, AutomationStepDTO step) {
		if ("AGENT".equals(step.kind())) {
			checkAgent(actor, rule, step, false);
			this.automationAgentGateway.requireReusableAnswer(actor, step.refId(), step.version());
		}
		var types = new HashSet<String>();
		for (var binding : step.bindings().values()) {
			if (binding.startsWith("$all."))
				types.add(binding.substring(5));
			else if ("$set".equals(binding) || "$object".equals(binding) || binding.startsWith("$field.")
					|| (("$id".equals(binding) || "$version".equals(binding))
							&& ("OBJECT".equals(rule.triggerType()) || rule.perMember())))
				types.add(rule.sourceId());
		}
		if (types.stream().anyMatch(type -> this.objectEventFeed.restrictedHistory(actor, type)))
			throw new BusinessException(403, "AUTOMATION_HISTORY_DENIED", "无法按当前对象权限复核旧步骤输出，请重新发起运行");
	}

	/**
	 * 每次重试复用持久化的步骤标识，助手侧拒绝重复请求，避免租约丢失后重复外发。
	 * @param actor 规则负责人
	 * @param rule 原始发布版本
	 * @param step 助手步骤
	 * @param bound 已代入前序结果的定义
	 * @param event 当前事件
	 * @param requestId 稳定的步骤标识
	 * @return 只读助手答复
	 */
	String answer(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, AutomationStepDTO step,
			AutomationDefinitionDTO bound, AutomationEventDTO event, String requestId) {
		// 前序步骤执行期间可能撤权，不能沿用领取时的身份和来源权限向模型发送数据。
		var current = this.automationEffectService.authorizeWorker(actor, rule);
		if ("OBJECT".equals(rule.triggerType()) || "OBJECT_SET".equals(rule.triggerType()))
			requireVisible(rule, this.objectEventFeed.properties(current, rule.sourceId()));
		checkAgent(current, rule, step, false);
		var values = this.automationEffectService.bind(bound.inputs(), event, null);
		var variables = new HashMap<String, String>();
		values.forEach((name, value) -> {
			if (name.startsWith("var."))
				variables.put(name.substring(4), value);
		});
		LOG.debug("自动化调用助手 requestId={} release={} inputs={}", requestId, step.version(), variables.size());
		return this.automationAgentGateway.invoke(current, step.refId(), step.version(), requestId,
				values.get("question"), variables);
	}

	/**
	 * @return 分支未选中时跳过，后面的独立步骤不受影响
	 */
	boolean selected(AutomationStepDTO step, Map<String, String> outputs) {
		return (step.condition().isEmpty() || step.expected().equals(outputs.get(step.condition()))) && step.bindings()
			.values()
			.stream()
			.filter(value -> value.startsWith("$step."))
			.allMatch(value -> outputs.containsKey(value.substring(6)));
	}

	/**
	 * @return 代入受控步骤输出。动态文本转成字面量，不能二次解释为表达式
	 */
	AutomationDefinitionDTO bind(AutomationDefinitionDTO rule, AutomationStepDTO step, Map<String, String> outputs) {
		Map<String, String> bindings = new HashMap<>();
		step.bindings().forEach((key, expression) -> {
			if (expression.startsWith("$step.")) {
				String value = outputs.get(expression.substring(6));
				if (value == null)
					throw invalid("依赖的函数未执行，请检查分支条件");
				bindings.put(key, value.startsWith("$") ? "$" + value : value);
			}
			else
				bindings.put(key, expression);
		});
		return rule.effect(step, bindings);
	}

	/**
	 * @return 条件已满足时的只读步骤预览，审批只核验人选
	 */
	public AutomationPreviewDTO preview(AuthenticatedIdentity actor, AutomationDefinitionDTO rule,
			AutomationEventDTO event) {
		String value = "";
		boolean matched = true;
		Map<String, String> outputs = new HashMap<>();
		if (rule.steps().isEmpty()) {
			if (!rule.functionId().isEmpty()) {
				value = this.automationEffectService.compute(actor, rule, event);
				matched = !rule.requireTrue() || "true".equals(value);
			}
			if (matched && !rule.actionId().isEmpty())
				this.automationEffectService.submit(actor, rule, event, value, UUID.randomUUID().toString(), true);
		}
		for (var step : rule.steps()) {
			if (!matched)
				break;
			if (!selected(step, outputs))
				continue;
			if ("AGENT".equals(step.kind()))
				return new AutomationPreviewDTO(true, "助手版本和绑定检查通过，预检不外发消息，不模拟后续步骤", event.kind(), event.id(),
						event.version(), "");
			var effect = bind(rule, step, outputs);
			if ("FUNCTION".equals(step.kind())) {
				value = this.automationEffectService.compute(actor, effect, event);
				outputs.put(step.key(), value);
				matched = !step.requireTrue() || "true".equals(value);
			}
			else if ("ACTION".equals(step.kind())) {
				this.automationEffectService.submit(actor, effect, event, "", UUID.randomUUID().toString(), true);
			}
		}
		return new AutomationPreviewDTO(matched, matched ? "预检通过，未提交动作、审批或通知" : "函数返回假，后续步骤将停止", event.kind(),
				event.id(), event.version(), value);
	}

	/**
	 * @return 受控错误，不包含函数值和审批内容
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(422, "AUTOMATION_PLAN_INVALID", message);
	}

}
