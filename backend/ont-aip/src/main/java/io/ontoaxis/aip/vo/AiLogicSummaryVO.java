package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AiLogicSummaryDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * AI 函数修订摘要。
 *
 * @param id 标识
 * @param name 名称
 * @param description 说明
 * @param version 修订号
 * @param release 最近发布修订号，未发布为零
 * @param note 修订说明
 * @param published 本修订是否已发布
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数修订摘要")
public record AiLogicSummaryVO(@Schema(description = "标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "修订号", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "最近发布修订号，未发布为零", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "修订说明", requiredMode = Schema.RequiredMode.REQUIRED) String note,
		@Schema(description = "本修订是否已发布", requiredMode = Schema.RequiredMode.REQUIRED) boolean published,
		@Schema(description = "审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param item AI 函数修订摘要
	 * @return 接口视图
	 */
	public static AiLogicSummaryVO from(AiLogicSummaryDTO item) {
		return new AiLogicSummaryVO(item.id(), item.name(), item.description(), item.version(), item.release(),
				item.note(), item.published(), item.audit());
	}
}
