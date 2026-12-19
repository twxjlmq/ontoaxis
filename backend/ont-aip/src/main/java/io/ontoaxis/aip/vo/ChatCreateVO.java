package io.ontoaxis.aip.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 新建会话。
 *
 * @param title 会话标题
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "新建会话")
public record ChatCreateVO(@NotBlank @Size(max = 100) @Schema(description = "会话标题",
		requiredMode = Schema.RequiredMode.REQUIRED) String title) {
}
