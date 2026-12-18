package io.ontoaxis.dataconnection.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.ontoaxis.dataconnection.dto.SourceFileVersionDTO;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 选中的文件及版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "选中的文件及版本")
public record SourceFileVersionVO(@NotBlank @Schema(description = "文件标识") String id,
		@NotNull @PositiveOrZero @Schema(description = "当前版本") Long version) {
	/**
	 * @return 业务层的文件版本条件
	 */
	public SourceFileVersionDTO toDTO() {
		return new SourceFileVersionDTO(id, version);
	}
}
