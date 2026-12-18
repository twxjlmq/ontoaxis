package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 修改文件显示名称。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "修改文件显示名称")
public record RenameSourceFileVO(@NotBlank @Size(max = 180) @Schema(description = "包含 .csv 的文件名") String name,
		@NotNull @PositiveOrZero @Schema(description = "当前版本") Long version) {

}
