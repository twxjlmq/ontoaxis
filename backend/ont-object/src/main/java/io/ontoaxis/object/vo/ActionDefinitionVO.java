package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.enums.ActionEffect;
import io.ontoaxis.object.enums.ObjectTypeStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/**
 * 动作规则、参数及提交条件。
 *
 * @param code 动作 API 名称
 * @param name 动作名称
 * @param description 说明，可为空串
 * @param status 动作状态
 * @param typeId 作用对象类型
 * @param effect 动作效果
 * @param linkTypeId 关联类型，非关联动作为空串
 * @param parameters 按表单顺序排列的属性编码
 * @param required 必须填写的参数编码
 * @param defaults 参数默认值
 * @param conditionField 条件属性，无条件时为空串
 * @param conditionValue 提交时要求的属性值
 * @param reviewer 同一身份域内的审批人主体，空串表示直接执行
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "动作规则、参数及提交条件")
public record ActionDefinitionVO(
		@NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "动作 API 名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@NotBlank @Size(max = 100) @Schema(description = "动作名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 1000) @Schema(description = "说明，可为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @EnumValue(enumClass = ObjectTypeStatus.class) @Schema(description = "动作状态",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = ObjectTypeStatus.class) String status,
		@NotBlank @Size(max = 36) @Schema(description = "作用对象类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@NotNull @EnumValue(enumClass = ActionEffect.class) @Schema(description = "动作效果",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = ActionEffect.class) String effect,
		@NotNull @Size(max = 36) @Schema(description = "关联类型，非关联动作为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String linkTypeId,
		@NotNull @Size(max = 100) @Schema(description = "按表单顺序排列的属性编码",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 64) String> parameters,
		@NotNull @Size(max = 100) @Schema(description = "必须填写的参数编码",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 64) String> required,
		@NotNull @Size(max = 100) @Schema(description = "参数默认值",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 64) String, @NotNull @Size(
						max = 4000) String> defaults,
		@NotNull @Size(max = 64) @Schema(description = "条件属性，无条件时为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String conditionField,
		@NotNull @Size(max = 4000) @Schema(description = "提交时要求的属性值",
				requiredMode = Schema.RequiredMode.REQUIRED) String conditionValue,
		@NotNull @Size(max = 255) @Schema(description = "同一身份域内的审批人主体，空串表示直接执行",
				requiredMode = Schema.RequiredMode.REQUIRED) String reviewer) {

	/**
	 * @param value 动作服务返回的结果
	 * @return 接口视图
	 */
	public static ActionDefinitionVO from(ActionDefinitionDTO value) {
		return new ActionDefinitionVO(value.code(), value.name(), value.description(), value.status(), value.typeId(),
				value.effect(), value.linkTypeId(), value.parameters(), value.required(), value.defaults(),
				value.conditionField(), value.conditionValue(), value.reviewer());
	}

	/**
	 * @return 动作服务使用的输入
	 */
	public ActionDefinitionDTO toDTO() {
		return new ActionDefinitionDTO(code, name, description, status, typeId, effect, linkTypeId, parameters,
				required, defaults, conditionField, conditionValue, reviewer);
	}

	/**
	 * 拒绝附加身份、审批结论等未声明字段。
	 * @param key 未声明字段
	 * @param value 字段值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("动作请求包含未声明的字段");
	}
}
