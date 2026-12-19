package io.ontoaxis.workshop.vo;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 保存工作流分支。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存工作流分支")
public record LineageBranchWriteVO(
		@NotNull @Size(max = 36) @Schema(description = "新建时传空字符串",
				requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotNull @PositiveOrZero @Schema(description = "新建时传零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotBlank @Size(max = 50) @Schema(description = "分支名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Valid @NotNull @Size(min = 1, max = 50) @Schema(description = "工作稿变更清单",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull LineageBranchChangeVO> changes) {

}
