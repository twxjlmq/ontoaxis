package io.ontoaxis.pipeline.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 部署检查中的输出结构。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "按节点区分的部署输出")
public record FlowOutputVO(@Schema(description = "输出节点标识", requiredMode = Schema.RequiredMode.REQUIRED) String nodeId,
		@Schema(description = "数据集名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "输出列", requiredMode = Schema.RequiredMode.REQUIRED) List<FlowFieldVO> fields) {
}
