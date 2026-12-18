package io.ontoaxis.logic.vo;

import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 函数详情。
 *
 * @param summary 函数摘要
 * @param definition 函数定义
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数详情")
public record LogicDetailVO(
		@Schema(description = "函数摘要", requiredMode = Schema.RequiredMode.REQUIRED) LogicSummaryVO summary,
		@Schema(description = "函数定义", requiredMode = Schema.RequiredMode.REQUIRED) LogicDefinitionVO definition) {

	/**
	 * @param source 函数服务返回的数据
	 * @return 函数详情视图
	 */
	public static LogicDetailVO from(LogicDetailDTO source) {
		return new LogicDetailVO(LogicSummaryVO.from(source.summary()), LogicDefinitionVO.from(source.definition()));
	}

}
