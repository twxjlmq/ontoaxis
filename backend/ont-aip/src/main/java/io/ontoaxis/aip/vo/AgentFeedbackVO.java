package io.ontoaxis.aip.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 评价正式答复。
 *
 * @param requestId 正式对话请求标识
 * @param helpful 答复是否有用
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "评价正式答复")
public record AgentFeedbackVO(
		@Schema(description = "正式对话请求标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 36) String requestId,
		@Schema(description = "答复是否有用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean helpful) {
	/**
	 * @param key 未声明字段
	 * @param value 未知输入
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("请求包含未声明的字段");
	}
}
