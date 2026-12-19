package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 分支操作。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "分支操作")
public record LineageBranchTransitionVO(
		@NotNull @Positive @Schema(description = "分支版本", requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotBlank @Size(max = 16) @Schema(description = "PROPOSE、WITHDRAW、DISCARD 或 MERGE",
				requiredMode = Schema.RequiredMode.REQUIRED) String operation) {

}
