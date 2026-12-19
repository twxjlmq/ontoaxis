package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;
import io.ontoaxis.object.dto.ObjectSecurityDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象类型安全策略。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象类型安全策略")
public record ObjectSecurityWriteVO(
		@PositiveOrZero @Schema(description = "策略并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@PositiveOrZero @Schema(description = "当前类型版本", requiredMode = Schema.RequiredMode.REQUIRED) long typeVersion,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@NotNull @Size(max = 32) @Schema(description = "访问规则",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull ObjectSecurityRuleVO> rules,
		@NotNull @Size(max = 500) @Schema(description = "属性模板",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull ObjectSecurityMaskVO> masks) {

	/** 转换为策略校验输入。 */
	public ObjectSecurityDTO toDTO() {
		return new ObjectSecurityDTO(version, typeVersion, enabled,
				rules.stream().map(ObjectSecurityRuleVO::toDTO).toList(),
				masks.stream().map(ObjectSecurityMaskVO::toDTO).toList(), null);
	}

	/** 拒绝未声明的策略参数，防止提交条件被忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("策略含有未声明的字段");
	}
}
