package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 提供商的乐观版本校验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "已读配置版本")
public record ModelVersionVO(@NotNull @PositiveOrZero @Schema(description = "预期配置版本") Long version) {
}
