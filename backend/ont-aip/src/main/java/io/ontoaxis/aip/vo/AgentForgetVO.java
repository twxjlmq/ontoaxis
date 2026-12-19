package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 清除本人会话中留存的问答。
 *
 * @param sessionId 本人对话标识
 * @param release 固定正式版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "清除本人会话中留存的问答")
public record AgentForgetVO(
		@Schema(description = "本人对话标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 36) String sessionId,
		@Schema(description = "固定正式版本", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Positive Long release) {
	@Override
	public String toString() {
		return "AgentForgetVO[redacted]";
	}
}
