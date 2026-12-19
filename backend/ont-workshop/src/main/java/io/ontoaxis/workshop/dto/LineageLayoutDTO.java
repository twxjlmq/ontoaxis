package io.ontoaxis.workshop.dto;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 画面只保留资源标识、坐标和用户批注，不保存资源快照。
 *
 * @param entries 画布节点
 * @param mode 着色方式
 * @param width 节点宽度
 * @param viewport 视口
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageLayoutDTO(
		@Schema(description = "画布节点", requiredMode = Schema.RequiredMode.REQUIRED) List<LineageEntryDTO> entries,
		@Schema(description = "着色方式", requiredMode = Schema.RequiredMode.REQUIRED) String mode,
		@Schema(description = "节点宽度", requiredMode = Schema.RequiredMode.REQUIRED) int width,
		@Schema(description = "视口") LineageViewportDTO viewport) {
	/** 单个资源或用户批注。 */
	public record LineageEntryDTO(
			@Schema(description = "类型及标识", requiredMode = Schema.RequiredMode.REQUIRED) String key,
			@Schema(description = "横坐标", requiredMode = Schema.RequiredMode.REQUIRED) double x,
			@Schema(description = "纵坐标", requiredMode = Schema.RequiredMode.REQUIRED) double y,
			@Schema(description = "固定") Boolean pin, @Schema(description = "配色") String color,
			@Schema(description = "批注") String note) {
	}

	/** 视口位置和缩放比例。 */
	public record LineageViewportDTO(@Schema(description = "横移", requiredMode = Schema.RequiredMode.REQUIRED) double x,
			@Schema(description = "纵移", requiredMode = Schema.RequiredMode.REQUIRED) double y,
			@Schema(description = "缩放", requiredMode = Schema.RequiredMode.REQUIRED) double zoom) {
	}
}
