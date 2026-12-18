package io.ontoaxis.automation.vo;

import java.util.Map;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.enums.AutomationEventKind;
import io.ontoaxis.automation.enums.AutomationMatchMode;
import io.ontoaxis.automation.enums.AutomationOperator;
import io.ontoaxis.automation.enums.AutomationTriggerType;
import io.ontoaxis.core.validation.EnumValue;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "自动化规则定义")
public record AutomationDefinitionVO(
		@NotBlank @Size(max = 100) @Schema(description = "规则名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 1000) @Schema(description = "说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @EnumValue(enumClass = AutomationTriggerType.class) @Schema(description = "触发源类型",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = AutomationTriggerType.class) String triggerType,
		@NotNull @Pattern(regexp = "(?:[0-9A-Fa-f]{8}(?:-[0-9A-Fa-f]{4}){3}-[0-9A-Fa-f]{12})?") @Schema(
				description = "对象类型或数据集标识，未选时为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String sourceId,
		@NotNull @EnumValue(enumClass = AutomationEventKind.class) @Schema(description = "触发事件种类",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = AutomationEventKind.class) String eventKind,
		@NotNull @EnumValue(enumClass = AutomationMatchMode.class) @Schema(description = "条件满足时的触发方式",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = AutomationMatchMode.class) String matchMode,
		@NotNull @Size(max = 128) @Schema(description = "条件属性编码，无条件时为空字符串",
				requiredMode = Schema.RequiredMode.REQUIRED) String field,
		@NotNull @EnumValue(enumClass = AutomationOperator.class) @Schema(description = "条件运算符",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = AutomationOperator.class) String operator,
		@NotNull @Size(max = 8192) @Schema(description = "比较值，无条件时为空字符串",
				requiredMode = Schema.RequiredMode.REQUIRED) String expected,
		@NotNull @Pattern(regexp = "(?:[0-9A-Fa-f]{8}(?:-[0-9A-Fa-f]{4}){3}-[0-9A-Fa-f]{12})?") @Schema(
				description = "Logic 函数标识，不调用时为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String functionId,
		@NotNull @PositiveOrZero @Schema(description = "函数发布序号，不调用时为零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long functionRelease,
		@NotNull @Size(max = 64) @Schema(description = "函数参数绑定，不调用时为空映射",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 128) String, @NotNull @Size(
						max = 8192) String> inputs,
		@NotNull @Schema(description = "后续效果是否要求函数返回真",
				requiredMode = Schema.RequiredMode.REQUIRED) Boolean requireTrue,
		@NotNull @Pattern(regexp = "(?:[0-9A-Fa-f]{8}(?:-[0-9A-Fa-f]{4}){3}-[0-9A-Fa-f]{12})?") @Schema(
				description = "动作类型标识，不提交时为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String actionId,
		@NotNull @PositiveOrZero @Schema(description = "动作发布版本，不提交时为零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long actionVersion,
		@NotNull @Size(max = 64) @Schema(description = "动作参数绑定，不提交时为空映射",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 128) String, @NotNull @Size(
						max = 8192) String> parameters,
		@NotNull @Size(max = 300) @Schema(description = "发送给负责人的站内通知，不发送时为空字符串",
				requiredMode = Schema.RequiredMode.REQUIRED) String notification,
		@Valid @Schema(description = "定时计划或对象集合评估频率", nullable = true) AutomationScheduleVO schedule,
		@PositiveOrZero @Max(2592000) @Schema(description = "冷却秒数，0 至 2592000") Integer cooldownSeconds,
		@Size(max = 20) @Schema(description = "按顺序执行的效果") List<@NotNull @Valid AutomationStepVO> steps) {

	/**
	 * @param source 服务返回的自动化规则定义
	 * @return 对外视图
	 */
	public static AutomationDefinitionVO from(AutomationDefinitionDTO source) {
		return new AutomationDefinitionVO(source.name(), source.description(), source.triggerType(), source.sourceId(),
				source.eventKind(), source.matchMode(), source.field(), source.operator(), source.expected(),
				source.functionId(), source.functionRelease(), source.inputs(), source.requireTrue(), source.actionId(),
				source.actionVersion(), source.parameters(), source.notification(),
				source.schedule() == null ? null : AutomationScheduleVO.from(source.schedule()),
				source.cooldownSeconds(), source.steps().stream().map(AutomationStepVO::from).toList());
	}

	/**
	 * @return 供保存和校验使用的工作定义
	 */
	public AutomationDefinitionDTO toDTO() {
		return new AutomationDefinitionDTO(this.name, this.description, this.triggerType, this.sourceId, this.eventKind,
				this.matchMode, this.field, this.operator, this.expected, this.functionId, this.functionRelease,
				this.inputs, this.requireTrue, this.actionId, this.actionVersion, this.parameters, this.notification,
				this.schedule == null ? null : this.schedule.toDTO(), this.cooldownSeconds,
				this.steps == null ? List.of() : this.steps.stream().map(AutomationStepVO::toDTO).toList());
	}

	/**
	 * @param key 未声明的字段
	 * @param value 拒绝额外的执行身份或调度参数
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("自动化请求包含未声明的字段");
	}

}
