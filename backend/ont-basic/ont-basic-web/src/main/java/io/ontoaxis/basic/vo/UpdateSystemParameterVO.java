package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 修改整数参数。
 *
 * @param value 新的参数值
 * @param version 预期版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "修改整数参数")
public record UpdateSystemParameterVO(
		@Schema(description = "新的参数值", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Integer value,
		@Schema(description = "预期版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Integer version) {

}
