package io.ontoaxis.automation.service.impl;

import io.ontoaxis.automation.service.ApprovalService;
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

	private final AutomationEffectService automationEffectService;

	private final ApprovalService approvalService;

	/** 组合单步效果与独立的逐级审批入口。 */
	public AutomationPlanService(AutomationEffectService automationEffectService, ApprovalService approvalService) {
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
		for (var step : rule.steps()) {
			if (!keys.add(step.key()))
				throw invalid("步骤编码不能重复");
			if (!step.condition().isEmpty() && !functions.contains(step.condition()))
				throw invalid("分支条件只能引用前面的函数");
			validateStep(actor, rule, step, functions, fields);
			if ("FUNCTION".equals(step.kind()))
				functions.add(step.key());
		}
	}

	/** 防止隐藏参数、未声明依赖和不同类型步骤的混合配置。 */
	private void validateStep(AuthenticatedIdentity actor, AutomationDefinitionDTO rule, AutomationStepDTO step,
			Set<String> functions, Set<String> fields) {
		boolean approval = "APPROVAL".equals(step.kind());
		boolean function = "FUNCTION".equals(step.kind());
		boolean reference = function || "ACTION".equals(step.kind());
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
			if (value.equals("$count") && !"OBJECT_SET".equals(rule.triggerType()))
				throw invalid("只有对象集合提供数量");
			if (value.equals("$time") && rule.schedule() == null)
				throw invalid("请选择定时计划");
			if (value.startsWith("$field.") && !fields.contains(value.substring(7)))
				throw invalid("引用的对象属性不可用");
		}
		this.automationEffectService.validate(actor, rule.effect(step, step.bindings()));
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
