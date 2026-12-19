package io.ontoaxis.dataset.vo;

import java.util.List;
import io.ontoaxis.dataset.dto.DatasetFieldLineageDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 展示可证实的字段来源，不返回表达式字面值和 SQL。
 *
 * @param field 数据集字段
 * @param type 字段类型
 * @param sources 来源字段
 * @param nodes 路径中的节点
 * @param complete 是否已完整追溯
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "固定数据集修订的字段依赖")
public record DatasetFieldLineageVO(
		@Schema(description = "数据集字段", requiredMode = Schema.RequiredMode.REQUIRED) String field,
		@Schema(description = "输出类型", requiredMode = Schema.RequiredMode.REQUIRED) String type,
		@Schema(description = "已确认的来源字段", requiredMode = Schema.RequiredMode.REQUIRED) List<String> sources,
		@Schema(description = "从来源到输出的节点标识", requiredMode = Schema.RequiredMode.REQUIRED) List<String> nodes,
		@Schema(description = "依赖是否完整", requiredMode = Schema.RequiredMode.REQUIRED) boolean complete) {
	/**
	 * 转换已确认的字段类型、来源和路径，保留无法完整追溯的标记。
	 * @param item 选定修订的单列血缘
	 * @return 仅含可见血缘的接口结果
	 */
	public static DatasetFieldLineageVO from(DatasetFieldLineageDTO item) {
		var row = item.lineage();
		return new DatasetFieldLineageVO(row.field(), item.type(), row.sources(), row.nodes(), row.complete());
	}
}
