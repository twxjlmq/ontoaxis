package io.ontoaxis.basic.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

@Schema(description = "任务操作请求")
public record TaskVersionVO(@NotNull @PositiveOrZero @Schema(description = "任务版本") Long version) {
}
