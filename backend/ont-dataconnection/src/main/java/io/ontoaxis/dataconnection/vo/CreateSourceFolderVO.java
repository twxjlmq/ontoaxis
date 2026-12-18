package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 新建接入目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "新建接入目录")
public record CreateSourceFolderVO(@NotBlank @Size(max = 80) @Schema(description = "目录名") String name,
		@Schema(description = "父级标识，根目录为空", nullable = true) String parentId) {

}
