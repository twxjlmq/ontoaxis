package io.ontoaxis.aip.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 开启或关闭指定正式版本的函数调用。
 *
 * @param release 正式版本
 * @param enabled 目标状态
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "助手函数启停")
public record AgentFunctionConfigVO(
		@NotNull @Positive @Schema(description = "正式版本", requiredMode = Schema.RequiredMode.REQUIRED) Long release,
		@NotNull @Schema(description = "是否允许函数调用", requiredMode = Schema.RequiredMode.REQUIRED) Boolean enabled) {
}
