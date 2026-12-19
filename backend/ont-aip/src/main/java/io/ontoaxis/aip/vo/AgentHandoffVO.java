package io.ontoaxis.aip.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 转入会话核对动作建议。
 *
 * @param requestId 正式对话请求标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "转入会话核对动作建议")
public record AgentHandoffVO(@Schema(description = "正式对话请求标识",
		requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 36) String requestId) {
	/**
	 * @param key 未声明字段
	 * @param value 未知输入
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("请求包含未声明的字段");
	}
}
