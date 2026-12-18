package io.ontoaxis.access.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 启用接入应用。
 *
 * @param clientId 客户端标识
 * @param version 当前版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "启用接入应用")
public record EnableMachineVO(
		@Schema(description = "客户端标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 128) String clientId,
		@Schema(description = "当前版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version) {

}
