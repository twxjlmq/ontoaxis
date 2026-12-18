package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 启停数据源。 */
@Schema(description = "启停数据源")
public record SwitchDataSourceVO(
		@NotNull @Schema(description = "启用状态", requiredMode = Schema.RequiredMode.REQUIRED) Boolean enabled,
		@NotNull @PositiveOrZero @Schema(description = "版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version) {
}
