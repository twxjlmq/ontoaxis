package io.ontoaxis.aip.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 会话版本。
 *
 * @param version 工作版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "会话版本")
public record ChatVersionVO(
		@NotNull @Positive @Schema(description = "工作版本", requiredMode = Schema.RequiredMode.REQUIRED) Long version) {
}
