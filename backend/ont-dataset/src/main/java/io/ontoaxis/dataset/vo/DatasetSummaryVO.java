package io.ontoaxis.dataset.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataset.dto.DatasetSummaryDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 数据集目录项。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据集目录项")
public record DatasetSummaryVO(@Schema(description = "标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "所属分类", requiredMode = Schema.RequiredMode.REQUIRED) String category,
		@Schema(description = "一行代表的业务含义", requiredMode = Schema.RequiredMode.REQUIRED) String grain,
		@Schema(description = "用途说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "负责人", requiredMode = Schema.RequiredMode.REQUIRED) String owner,
		@Schema(description = "当前定义版本", requiredMode = Schema.RequiredMode.REQUIRED) long currentVersion,
		@Schema(description = "最近部署版本", requiredMode = Schema.RequiredMode.REQUIRED) long latestVersion,
		@Schema(description = "并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "数据集对应的管道输出节点") String outputId,
		@Schema(description = "记录审计信息", nullable = true) RecordAuditDTO audit) {
	/** 仅返回展示所需的字段。 */
	public static DatasetSummaryVO from(DatasetSummaryDTO item) {
		return summary(item, null);
	}

	/**
	 * @param item 管道当前绑定的数据集
	 * @return 含输出节点标识的摘要，仅用于具有管道查看权限的输出列表
	 */
	public static DatasetSummaryVO fromOutput(DatasetSummaryDTO item) {
		return summary(item, item.outputId());
	}

	/**
	 * @param item 当前目录
	 * @param outputId 经授权可见的管道节点，目录查询时为空
	 * @return 目录摘要
	 */
	private static DatasetSummaryVO summary(DatasetSummaryDTO item, String outputId) {
		return new DatasetSummaryVO(item.id(), item.name(), item.category(), item.grain(), item.description(),
				item.owner(), item.currentVersion(), item.latestVersion(), item.version(), outputId, item.audit());
	}
}
