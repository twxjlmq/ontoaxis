package io.ontoaxis.automation.dto;

import java.util.List;
import java.util.Map;

import io.ontoaxis.object.dto.ObjectFilterDTO;

/**
 * 自动化规则定义。
 *
 * @param name 规则名称
 * @param description 说明
 * @param triggerType 触发源类型
 * @param sourceId 对象类型或数据集标识，未选时为空字符串
 * @param eventKind 触发事件种类
 * @param matchMode 条件满足时的触发方式
 * @param field 条件属性编码，无条件时为空字符串
 * @param operator 条件运算符
 * @param expected 比较值，无条件时为空字符串
 * @param functionId Logic 函数标识，不调用时为空字符串
 * @param functionRelease 函数发布序号，不调用时为零
 * @param inputs 函数参数绑定，不调用时为空映射
 * @param requireTrue 后续效果是否要求函数返回真
 * @param actionId 动作类型标识，不提交时为空字符串
 * @param actionVersion 动作发布版本，不提交时为零
 * @param parameters 动作参数绑定，不提交时为空映射
 * @param notification 发送给负责人的站内通知，不发送时为空字符串
 * @param schedule 显式选择的时间计划或集合评估频率
 * @param cooldownSeconds 规则冷却秒数，零关闭
 * @param steps 按顺序配置的效果，空列表沿用旧版本定义
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationDefinitionDTO(String name, String description, String triggerType, String sourceId,
		String eventKind, String matchMode, String field, String operator, String expected, String functionId,
		long functionRelease, Map<String, String> inputs, boolean requireTrue, String actionId, long actionVersion,
		Map<String, String> parameters, String notification, AutomationScheduleDTO schedule, Integer cooldownSeconds,
		List<AutomationStepDTO> steps) {

	/**
	 * @param value 声明的绑定表达式，保留双美元符号转义
	 * @return 是否需要将集合查询单独传给函数
	 */
	public static boolean isSetBinding(String value) {
		return "$set".equals(value) || "$object".equals(value) || value.startsWith("$all.");
	}

	/**
	 * @return 恢复运行时仍需复核读取权限的集合依赖，兼容单函数和多步骤定义
	 */
	public boolean readsObjectSets() {
		return this.inputs.values().stream().anyMatch(AutomationDefinitionDTO::isSetBinding) || this.steps.stream()
			.filter(step -> "FUNCTION".equals(step.kind()))
			.flatMap(step -> step.bindings().values().stream())
			.anyMatch(AutomationDefinitionDTO::isSetBinding);
	}

	/**
	 * @return 触发取样与函数引用同一集合时共享的筛选条件，不含触发数量阈值
	 */
	public List<ObjectFilterDTO> setFilters() {
		return "ALWAYS".equals(this.operator) ? List.of()
				: List.of(new ObjectFilterDTO(this.field, this.operator, this.expected));
	}

	/**
	 * @return 将一个已绑定步骤交给既有函数、动作或通知入口，不改变触发条件
	 */
	public AutomationDefinitionDTO effect(AutomationStepDTO step, Map<String, String> arguments) {
		return effect(step, arguments, steps);
	}

	/**
	 * 审批恢复只能检查实际动作及之前的步骤。步骤标识由已持久化的执行记录提供。
	 * @param key 触发本次审批的唯一动作步骤
	 * @return 含原始绑定与此前依赖的规则
	 */
	public AutomationDefinitionDTO approvalEffect(String key) {
		for (int i = 0; i < steps.size(); i++) {
			var step = steps.get(i);
			if (key.equals(step.key()) && "ACTION".equals(step.kind()))
				return effect(step, step.bindings(), steps.subList(0, i + 1));
		}
		throw new IllegalStateException("审批请求无法定位原动作步骤");
	}

	private AutomationDefinitionDTO effect(AutomationStepDTO step, Map<String, String> arguments,
			List<AutomationStepDTO> sequence) {
		boolean function = "FUNCTION".equals(step.kind()) || "AGENT".equals(step.kind());
		boolean action = "ACTION".equals(step.kind());
		return new AutomationDefinitionDTO(name, description, triggerType, sourceId, eventKind, matchMode, field,
				operator, expected, function ? step.refId() : "", function ? step.version() : 0,
				function ? arguments : Map.of(), function && step.requireTrue(), action ? step.refId() : "",
				action ? step.version() : 0, action ? arguments : Map.of(),
				"NOTIFY".equals(step.kind()) ? step.text() : "", schedule, cooldownSeconds, sequence);
	}

	/**
	 * @return 当前版本是否包含该效果
	 */
	public boolean includes(String kind) {
		return steps.stream().anyMatch(step -> step.kind().equals(kind));
	}

	/**
	 * @return 是否绑定了固定版本的已保存集合
	 */
	public boolean usesSavedSet() {
		return schedule != null && !schedule.setId().isEmpty();
	}

	/**
	 * @return 是否按每个当前、新增或退出成员独立触发
	 */
	public boolean perMember() {
		return "OBJECT_SET".equals(triggerType) && schedule != null && !"COUNT".equals(schedule.memberMode());
	}

	/** 固定参数绑定，防止校验后被调用方修改。 */
	public AutomationDefinitionDTO {
		cooldownSeconds = cooldownSeconds == null ? 0 : cooldownSeconds;
		steps = steps == null ? List.of() : List.copyOf(steps);
		inputs = Map.copyOf(inputs);
		parameters = Map.copyOf(parameters);
	}

}
