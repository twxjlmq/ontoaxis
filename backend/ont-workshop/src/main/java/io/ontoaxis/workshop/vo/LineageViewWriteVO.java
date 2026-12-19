package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import io.ontoaxis.workshop.dto.LineageLayoutDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 新建或基于所见修订更新，不接受调用人身份和审计字段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageViewWriteVO(
		@NotNull @Size(max = 36) @Schema(description = "新建传空字符串",
				requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotNull @PositiveOrZero @Schema(description = "新建为零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotBlank @Size(max = 50) @Schema(description = "画面名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@NotNull @Schema(description = "画面状态", requiredMode = Schema.RequiredMode.REQUIRED) LineageLayoutDTO layout,
		@NotNull @Size(max = 255) @Schema(description = "只读接收人主体，私有传空",
				requiredMode = Schema.RequiredMode.REQUIRED) String recipient) {
}
