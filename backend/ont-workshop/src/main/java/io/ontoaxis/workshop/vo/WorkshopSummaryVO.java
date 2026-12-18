package io.ontoaxis.workshop.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.workshop.dto.WorkshopSummaryDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 应用摘要。
 *
 * @param id 应用标识
 * @param name 应用名称
 * @param description 应用说明
 * @param version 工作版本
 * @param release 发布序号，未发布为零
 * @param changed 是否有未发布更改
 * @param audit 创建与更新信息，历史发布只含创建信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "应用摘要")
public record WorkshopSummaryVO(@Schema(description = "应用标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "应用名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "应用说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "工作版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "发布序号，未发布为零", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "是否有未发布更改", requiredMode = Schema.RequiredMode.REQUIRED) boolean changed,
		@Schema(description = "创建与更新信息，历史发布只含创建信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param item 应用摘要快照
	 * @return 接口展示值
	 */
	public static WorkshopSummaryVO from(WorkshopSummaryDTO item) {
		return new WorkshopSummaryVO(item.id(), item.name(), item.description(), item.version(), item.release(),
				item.changed(), item.audit());
	}

}
