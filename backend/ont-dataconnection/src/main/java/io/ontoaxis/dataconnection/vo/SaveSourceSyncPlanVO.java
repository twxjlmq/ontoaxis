package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 仅接受固定间隔，来源和接口须与查看时的版本一致。
 *
 * @param endpointId 接口标识，在线文档为空
 * @param endpointVersion 接口配置版本，在线文档为零
 * @param sourceVersion 来源配置版本
 * @param version 计划版本
 * @param intervalMinutes 同步间隔分钟数
 * @param enabled 是否启用定时同步
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存或停用定时同步")
public record SaveSourceSyncPlanVO(@Schema(description = "GET 接口标识，在线文档省略") @Size(max = 50) String endpointId,
		@NotNull @PositiveOrZero @Schema(description = "接口版本，在线文档传零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long endpointVersion,
		@NotNull @PositiveOrZero @Schema(description = "来源版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long sourceVersion,
		@NotNull @PositiveOrZero @Schema(description = "计划版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Min(5) @Max(43200) @Schema(description = "间隔分钟",
				requiredMode = Schema.RequiredMode.REQUIRED) Integer intervalMinutes,
		@NotNull @Schema(description = "启用定时同步", requiredMode = Schema.RequiredMode.REQUIRED) Boolean enabled) {
}
