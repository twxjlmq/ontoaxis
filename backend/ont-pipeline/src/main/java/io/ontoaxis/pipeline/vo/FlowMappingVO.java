package io.ontoaxis.pipeline.vo;

import io.ontoaxis.pipeline.dto.FlowMappingDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 状态映射、关联键对或输出字段映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "状态映射、关联键对或输出字段映射")
public record FlowMappingVO(
		@NotNull @Size(max = 256) @Schema(description = "原编码、左侧键或上游字段",
				requiredMode = Schema.RequiredMode.REQUIRED) String from,
		@NotNull @Size(max = 256) @Schema(description = "目标编码、右侧键或输出字段名",
				requiredMode = Schema.RequiredMode.REQUIRED) String to) {
	/**
	 * @return 经入口验证的规则参数
	 */
	public FlowMappingDTO toDTO() {
		return new FlowMappingDTO(from, to);
	}

	/**
	 * @param row 服务结果
	 * @return 向当前用户展示的内容
	 */
	public static FlowMappingVO fromDTO(FlowMappingDTO row) {
		return new FlowMappingVO(row.from(), row.to());
	}
}
