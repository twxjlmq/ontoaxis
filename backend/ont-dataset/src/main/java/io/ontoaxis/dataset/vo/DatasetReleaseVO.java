package io.ontoaxis.dataset.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 编辑数据集元数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "编辑数据集元数据")
public record DatasetReleaseVO(@Schema(description = "数据集名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "分类", requiredMode = Schema.RequiredMode.REQUIRED) String category,
		@Schema(description = "一行代表什么", requiredMode = Schema.RequiredMode.REQUIRED) String grain,
		@Schema(description = "用途说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "管道标识", requiredMode = Schema.RequiredMode.REQUIRED) String flowId,
		@Schema(description = "管道版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "目录并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "字段口径", requiredMode = Schema.RequiredMode.REQUIRED) List<DatasetFieldVO> fields) {
}
