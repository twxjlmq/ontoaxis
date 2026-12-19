package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * AI 函数版本操作。
 *
 * @param version 修订号
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数版本操作")
public record AiLogicVersionVO(
		@NotNull @Positive @Schema(description = "修订号", requiredMode = Schema.RequiredMode.REQUIRED) Long version) {
	@Override
	public String toString() {
		return "AiLogicVersionVO[redacted]";
	}
}
