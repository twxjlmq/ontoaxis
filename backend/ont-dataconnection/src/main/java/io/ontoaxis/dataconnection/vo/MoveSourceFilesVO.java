package io.ontoaxis.dataconnection.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 移动接入文件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "移动接入文件")
public record MoveSourceFilesVO(
		@NotNull @Size(min = 1,
				max = 100) @Schema(description = "选中的文件") List<@NotNull @Valid SourceFileVersionVO> files,
		@Schema(description = "目标目录，根目录为空", nullable = true) String folderId) {

}
