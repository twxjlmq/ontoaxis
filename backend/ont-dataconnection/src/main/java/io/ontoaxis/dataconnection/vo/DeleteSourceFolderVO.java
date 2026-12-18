package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 删除空目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "删除空目录")
public record DeleteSourceFolderVO(@NotNull @PositiveOrZero @Schema(description = "当前版本") Long version) {

}
