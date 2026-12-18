package io.ontoaxis.pipeline.vo;

import java.util.List;
import io.ontoaxis.pipeline.dto.SaveFlowDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;

/**
 * 管道规则图。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "管道规则图")
public record SaveFlowVO(
		@NotBlank @Size(max = 80) @Schema(description = "管道名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 500) @Schema(description = "用途说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@PositiveOrZero @Schema(description = "预期保存版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Valid @NotNull @Size(max = 32) @Schema(description = "规则及布局",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull FlowNodeVO> nodes) {
	/**
	 * @return 经入口验证的规则参数
	 */
	public SaveFlowDTO toDTO() {
		return new SaveFlowDTO(name, description, version,
				nodes == null ? null : nodes.stream().map(FlowNodeVO::toDTO).toList());
	}
}
