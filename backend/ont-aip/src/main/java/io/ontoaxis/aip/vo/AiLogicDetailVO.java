package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AiLogicDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * AI 函数详情。
 *
 * @param summary 修订摘要
 * @param definition 编排定义
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数详情")
public record AiLogicDetailVO(
		@Schema(description = "修订摘要", requiredMode = Schema.RequiredMode.REQUIRED) AiLogicSummaryVO summary,
		@Schema(description = "编排定义", requiredMode = Schema.RequiredMode.REQUIRED) AiLogicDefinitionVO definition) {

	/**
	 * @param item AI 函数详情
	 * @return 接口视图
	 */
	public static AiLogicDetailVO from(AiLogicDetailDTO item) {
		return new AiLogicDetailVO(AiLogicSummaryVO.from(item.summary()), AiLogicDefinitionVO.from(item.definition()));
	}
}
