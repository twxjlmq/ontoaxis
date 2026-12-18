package io.ontoaxis.workshop.vo;

import io.ontoaxis.workshop.dto.WorkshopDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 应用详情。
 *
 * @param summary 应用摘要
 * @param definition 应用定义
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "应用详情")
public record WorkshopDetailVO(
		@Schema(description = "应用摘要", requiredMode = Schema.RequiredMode.REQUIRED) WorkshopSummaryVO summary,
		@Schema(description = "应用定义", requiredMode = Schema.RequiredMode.REQUIRED) WorkshopDefinitionVO definition) {

	/**
	 * @param item 应用详情快照
	 * @return 接口展示值
	 */
	public static WorkshopDetailVO from(WorkshopDetailDTO item) {
		return new WorkshopDetailVO(WorkshopSummaryVO.from(item.summary()),
				WorkshopDefinitionVO.from(item.definition()));
	}

}
