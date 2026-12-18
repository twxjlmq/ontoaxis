package io.ontoaxis.dataset.vo;

import java.util.List;

import io.ontoaxis.pipeline.dto.PipelinePlanDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 已部署管道的输出。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "已部署管道的输出")
public record DatasetPlanVO(@Schema(description = "管道标识", requiredMode = Schema.RequiredMode.REQUIRED) String flowId,
		@Schema(description = "管道版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "管道名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "参数化只读语句", requiredMode = Schema.RequiredMode.REQUIRED) String sql,
		@Schema(description = "输出结构", requiredMode = Schema.RequiredMode.REQUIRED) List<DatasetOutputVO> fields,
		@Schema(description = "依赖来源", requiredMode = Schema.RequiredMode.REQUIRED) List<DatasetInputVO> inputs) {
	/** 仅返回展示所需的字段。 */
	public static DatasetPlanVO from(PipelinePlanDTO item, boolean upstream) {
		if (!upstream)
			return new DatasetPlanVO("", 0, "", "",
					item.fields().stream().map(f -> new DatasetOutputVO(f.name(), f.type(), "")).toList(), List.of());
		return new DatasetPlanVO(item.flowId(), item.release(), item.name(), item.sql(),
				item.fields().stream().map(DatasetOutputVO::from).toList(),
				item.inputs().stream().map(DatasetInputVO::from).toList());
	}
}
