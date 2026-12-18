package io.ontoaxis.dataset.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 数据集定义与版本历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据集定义与版本历史")
public record DatasetDetailVO(
		@Schema(description = "目录信息", requiredMode = Schema.RequiredMode.REQUIRED) DatasetSummaryVO summary,
		@Schema(description = "所选版本", requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@Schema(description = "版本名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "分类", requiredMode = Schema.RequiredMode.REQUIRED) String category,
		@Schema(description = "行粒度", requiredMode = Schema.RequiredMode.REQUIRED) String grain,
		@Schema(description = "说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "查询定义", requiredMode = Schema.RequiredMode.REQUIRED) DatasetPlanVO plan,
		@Schema(description = "字段口径", requiredMode = Schema.RequiredMode.REQUIRED) List<DatasetFieldVO> fields,
		@Schema(description = "最近部署记录", requiredMode = Schema.RequiredMode.REQUIRED) List<DatasetVersionVO> versions) {
}
