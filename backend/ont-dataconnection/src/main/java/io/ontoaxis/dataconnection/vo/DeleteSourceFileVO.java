package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 版本不匹配时必须刷新。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "删除文件请求")
public record DeleteSourceFileVO(@NotNull @PositiveOrZero @Schema(description = "原件版本") Long version) {
}
