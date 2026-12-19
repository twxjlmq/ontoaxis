package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 更新 AI 函数。
 *
 * @param version 修订号
 * @param definition 编排定义
 * @param note 修订说明
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "更新 AI 函数")
public record AiLogicUpdateVO(
		@NotNull @Positive @Schema(description = "修订号", requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@Valid @NotNull @Schema(description = "编排定义",
				requiredMode = Schema.RequiredMode.REQUIRED) AiLogicDefinitionVO definition,
		@NotNull @Size(max = 200) @Schema(description = "修订说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String note) {
	@Override
	public String toString() {
		return "AiLogicUpdateVO[redacted]";
	}
}
