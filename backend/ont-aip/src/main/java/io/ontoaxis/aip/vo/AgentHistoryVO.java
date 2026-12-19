package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentHistoryDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 本轮选择发送的前文
 *
 * @param question 此前问题
 * @param answer 此前回答
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "本轮选择发送的前文")
public record AgentHistoryVO(
		@NotBlank @Size(max = 2000) @Schema(description = "此前问题",
				requiredMode = Schema.RequiredMode.REQUIRED) String question,
		@NotBlank @Size(max = 8192) @Schema(description = "此前回答",
				requiredMode = Schema.RequiredMode.REQUIRED) String answer) {
	/**
	 * @return 业务输入
	 */
	public AgentHistoryDTO toDTO() {
		return new AgentHistoryDTO(question, answer);
	}

	@Override
	public String toString() {
		return "AgentHistoryVO[redacted]";
	}
}
