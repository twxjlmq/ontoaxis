package io.ontoaxis.automation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 单人审核决定。
 *
 * @param approve 是否通过
 * @param comment 审核意见
 * @author 乌草坡
 * @since 0.1.0
 */
public record ReviewDecisionVO(
		@Schema(description = "是否通过", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean approve,
		@Schema(description = "审核意见",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 500) String comment) {
}
