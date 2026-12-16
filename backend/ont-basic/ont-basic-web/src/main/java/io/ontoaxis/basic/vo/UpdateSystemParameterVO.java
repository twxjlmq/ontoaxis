package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 修改整数参数。
 *
 * @param value 新的参数值
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "修改整数参数")
public record UpdateSystemParameterVO(
		@Schema(description = "新的参数值", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Integer value) {

}
