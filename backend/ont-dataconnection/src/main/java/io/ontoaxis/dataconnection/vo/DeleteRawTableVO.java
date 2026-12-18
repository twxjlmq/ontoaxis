package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 版本不匹配时必须刷新。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "删除原始表登记请求")
public record DeleteRawTableVO(@NotNull @PositiveOrZero @Schema(description = "原始表版本",
		requiredMode = Schema.RequiredMode.REQUIRED) Long version) {
}
