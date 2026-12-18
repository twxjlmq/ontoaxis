package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 接口操作的版本条件。
 *
 * @param sourceVersion 预期数据源版本
 * @param version 预期接口配置版本
 * @param confirmPost 是否已确认 POST 请求可能改变来源数据
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "接口操作的版本条件")
public record ApiEndpointActionVO(
		@Schema(description = "预期数据源版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @PositiveOrZero @NotNull Long sourceVersion,
		@Schema(description = "预期接口配置版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @PositiveOrZero @NotNull Long version,
		@Schema(description = "是否已确认 POST 请求可能改变来源数据",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean confirmPost) {

}
