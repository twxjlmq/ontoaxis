package io.ontoaxis.wiki.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 词条写入请求。
 *
 * @param version 新增为零，编辑为工作版本
 * @param definition 词条内容
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "词条写入请求")
public record WikiWriteVO(
		@NotNull @PositiveOrZero @Schema(description = "新增为零，编辑为工作版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Valid @Schema(description = "词条内容",
				requiredMode = Schema.RequiredMode.REQUIRED) WikiDefinitionVO definition) {
}
