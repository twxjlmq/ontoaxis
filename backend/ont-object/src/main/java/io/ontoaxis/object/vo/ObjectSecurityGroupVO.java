package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import io.ontoaxis.object.dto.ObjectSecurityGroupDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 行条件组。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "行条件组")
public record ObjectSecurityGroupVO(
		@NotNull @Size(max = 4) @Schema(description = "全部或任一",
				requiredMode = Schema.RequiredMode.REQUIRED) String match,
		@NotNull @Size(max = 8) @NotEmpty @Schema(description = "本组条件",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull ObjectSecurityConditionVO> conditions) {

	/** 转换为策略校验输入。 */
	public ObjectSecurityGroupDTO toDTO() {
		return new ObjectSecurityGroupDTO(match, conditions.stream().map(ObjectSecurityConditionVO::toDTO).toList());
	}

	/** 拒绝未声明的策略参数，防止提交条件被忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("策略含有未声明的字段");
	}

	/** 返回策略视图。 */
	public static ObjectSecurityGroupVO from(ObjectSecurityGroupDTO v) {
		return new ObjectSecurityGroupVO(v.match(),
				v.conditions().stream().map(ObjectSecurityConditionVO::from).toList());
	}
}
