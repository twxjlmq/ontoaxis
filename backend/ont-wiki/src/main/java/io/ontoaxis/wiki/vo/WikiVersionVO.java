package io.ontoaxis.wiki.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 词条版本请求。
 *
 * @param version 当前工作版本
 * @param comment 处理意见，驳回时必填
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "词条版本请求")
public record WikiVersionVO(
		@NotNull @PositiveOrZero @Schema(description = "当前工作版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Size(max = 500) @Schema(description = "处理意见，驳回时必填",
				requiredMode = Schema.RequiredMode.REQUIRED) String comment) {
}
