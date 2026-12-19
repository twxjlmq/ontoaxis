package io.ontoaxis.app.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 单项只读检查结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "单项只读检查结果")
public record LineageActionCheckVO(
		@Schema(description = "检查项", requiredMode = Schema.RequiredMode.REQUIRED) String label,
		@Schema(description = "PASSED、BLOCKED 或 UNKNOWN", requiredMode = Schema.RequiredMode.REQUIRED) String state,
		@Schema(description = "结论说明", requiredMode = Schema.RequiredMode.REQUIRED) String reason) {
}
