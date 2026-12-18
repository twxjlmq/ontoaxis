package io.ontoaxis.pipeline.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;

/**
 * 编译或试跑目标。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "编译或试跑目标")
public record FlowPreviewRequestVO(
		@Valid @NotNull @Size(min = 1, max = 32) @Schema(description = "规则及布局",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull FlowNodeVO> nodes,
		@Size(max = 70) @Schema(description = "目标节点，省略时取输出") String nodeId) {
}
