package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

/**
 * 恢复本地内容版本。
 *
 * @param sourceVersion 来源配置版本
 * @param endpointId 接口标识，在线文档可空
 * @param endpointVersion 接口配置版本，在线文档为零
 * @param currentId 操作前看到的当前版本标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "恢复本地内容版本")
public record RestoreSourceVersionVO(
		@Schema(description = "来源配置版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long sourceVersion,
		@Schema(description = "接口标识，在线文档可空") @Size(max = 50) String endpointId,
		@Schema(description = "接口配置版本，在线文档为零",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long endpointVersion,
		@Schema(description = "操作前看到的当前版本标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 50) String currentId) {

}
