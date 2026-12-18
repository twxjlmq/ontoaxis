package io.ontoaxis.pipeline.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 管道版本校验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "管道版本校验")
public record FlowVersionVO(
		@PositiveOrZero @Schema(description = "预期保存版本", requiredMode = Schema.RequiredMode.REQUIRED) long version) {
}
