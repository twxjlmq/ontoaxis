package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.ontoaxis.object.dto.ObjectSecurityMaskDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 字段脱敏模板。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "字段脱敏模板")
public record ObjectSecurityMaskVO(
		@NotNull @Size(max = 64) @Schema(description = "属性编码",
				requiredMode = Schema.RequiredMode.REQUIRED) String property,
		@NotNull @Size(max = 16) @Schema(description = "模板类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@PositiveOrZero @Max(32) @Schema(description = "保留前缀长度",
				requiredMode = Schema.RequiredMode.REQUIRED) int prefix,
		@PositiveOrZero @Max(32) @Schema(description = "保留后缀长度",
				requiredMode = Schema.RequiredMode.REQUIRED) int suffix,
		@NotNull @Size(max = 2) @Schema(description = "遮盖字符",
				requiredMode = Schema.RequiredMode.REQUIRED) String symbol) {

	/** 转换为策略校验输入。 */
	public ObjectSecurityMaskDTO toDTO() {
		return new ObjectSecurityMaskDTO(property, kind, prefix, suffix, symbol);
	}

	/** 拒绝未声明的策略参数，防止提交条件被忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("策略含有未声明的字段");
	}

	/** 返回策略视图。 */
	public static ObjectSecurityMaskVO from(ObjectSecurityMaskDTO v) {
		return new ObjectSecurityMaskVO(v.property(), v.kind(), v.prefix(), v.suffix(), v.symbol());
	}
}
