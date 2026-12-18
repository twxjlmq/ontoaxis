package io.ontoaxis.workshop.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 应用只接收计算结果，不下发调试步骤或其他输入。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "组件计算结果")
public record WorkshopFunctionResultVO(
		@Schema(description = "计算结果", requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@Schema(description = "函数输出类型", requiredMode = Schema.RequiredMode.REQUIRED) String type) {
}
