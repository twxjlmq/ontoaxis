package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 移动或重命名接入目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "移动或重命名接入目录")
public record UpdateSourceFolderVO(@NotBlank @Size(max = 80) @Schema(description = "目录名") String name,
		@Schema(description = "父级标识，根目录为空", nullable = true) String parentId,
		@NotNull @PositiveOrZero @Schema(description = "当前版本") Long version) {

}
