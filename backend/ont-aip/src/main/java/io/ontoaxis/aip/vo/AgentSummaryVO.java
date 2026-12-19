package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentSummaryDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 助手版本摘要。
 *
 * @param id 助手标识
 * @param name 名称
 * @param description 说明
 * @param avatar 头像符号
 * @param version 修订版本号
 * @param release 最近发布的版本号，未发布为零
 * @param changed 是否尚未发布
 * @param note 保存说明
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "助手版本摘要")
public record AgentSummaryVO(@Schema(description = "助手标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "头像符号", requiredMode = Schema.RequiredMode.REQUIRED) String avatar,
		@Schema(description = "修订版本号", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "最近发布的版本号，未发布为零", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "是否尚未发布", requiredMode = Schema.RequiredMode.REQUIRED) boolean changed,
		@Schema(description = "保存说明", requiredMode = Schema.RequiredMode.REQUIRED) String note,
		@Schema(description = "审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {
	/**
	 * @param item 助手版本摘要
	 * @return 接口视图
	 */
	public static AgentSummaryVO from(AgentSummaryDTO item) {
		return new AgentSummaryVO(item.id(), item.name(), item.description(), item.avatar(), item.version(),
				item.release(), item.changed(), item.note(), item.audit());
	}
}
