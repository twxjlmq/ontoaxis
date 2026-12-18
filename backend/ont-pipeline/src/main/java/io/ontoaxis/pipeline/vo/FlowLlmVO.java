package io.ontoaxis.pipeline.vo;

import io.ontoaxis.pipeline.dto.FlowLlmDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 受控模型节点引用，不接受地址、密钥或任意请求头。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "Use LLM 节点配置")
public record FlowLlmVO(@NotBlank @Size(max = 50) @Schema(description = "提供商标识") String providerId,
		@NotNull @PositiveOrZero @Schema(description = "提供商版本") Long version,
		@NotBlank @Size(max = 128) @Schema(description = "模型标识") String model,
		@NotBlank @Size(max = 4000) @Schema(description = "文本处理指令") String prompt) {
	/**
	 * @return 内部模型引用
	 */
	public FlowLlmDTO toDTO() {
		return new FlowLlmDTO(providerId, version, model, prompt);
	}

	/**
	 * @param row 版本快照中的引用
	 * @return 展示配置
	 */
	public static FlowLlmVO fromDTO(FlowLlmDTO row) {
		return new FlowLlmVO(row.providerId(), row.version(), row.model(), row.prompt());
	}
}
