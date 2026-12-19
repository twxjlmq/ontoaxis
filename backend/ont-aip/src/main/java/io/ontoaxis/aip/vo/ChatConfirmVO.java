package io.ontoaxis.aip.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 用户确认预检结果后的提交请求。
 *
 * @param proposal 原动作建议
 * @param token 本次预检返回的凭证
 * @param confirmed 是否明确确认
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "确认会话中的动作")
public record ChatConfirmVO(
		@NotNull @Valid @Schema(description = "原动作建议",
				requiredMode = Schema.RequiredMode.REQUIRED) ChatActionVO proposal,
		@NotBlank @Size(max = 64) @Schema(description = "预检凭证",
				requiredMode = Schema.RequiredMode.REQUIRED) String token,
		@NotNull @Schema(description = "是否明确确认", requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed) {

	/**
	 * @param key 未声明字段
	 * @param value 未知输入
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("确认请求包含未声明的字段");
	}

	@Override
	public String toString() {
		return "ChatConfirmVO[redacted]";
	}
}
