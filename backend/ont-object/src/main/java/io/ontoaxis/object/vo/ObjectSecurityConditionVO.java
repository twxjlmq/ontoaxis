package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import io.ontoaxis.object.dto.ObjectSecurityConditionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象属性比较条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象属性比较条件")
public record ObjectSecurityConditionVO(
		@NotNull @Size(max = 64) @Schema(description = "比较属性编码",
				requiredMode = Schema.RequiredMode.REQUIRED) String property,
		@NotNull @Size(max = 8) @Schema(description = "比较运算符",
				requiredMode = Schema.RequiredMode.REQUIRED) String operator,
		@NotNull @Size(max = 20) @Schema(description = "比较值来源",
				requiredMode = Schema.RequiredMode.REQUIRED) String source,
		@NotNull @Size(max = 32) @Schema(description = "固定值列表",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 256) String> values) {

	/** 转换为策略校验输入。 */
	public ObjectSecurityConditionDTO toDTO() {
		return new ObjectSecurityConditionDTO(property, operator, source, values);
	}

	/** 拒绝未声明的策略参数，防止提交条件被忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("策略含有未声明的字段");
	}

	/** 返回策略视图。 */
	public static ObjectSecurityConditionVO from(ObjectSecurityConditionDTO v) {
		return new ObjectSecurityConditionVO(v.property(), v.operator(), v.source(), v.values());
	}
}
