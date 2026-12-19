package io.ontoaxis.wiki.vo;

import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 知识详情。
 *
 * @param summary 词条摘要
 * @param definition 词条正文与来源
 * @param origin 不可变来源，普通词条为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "知识详情")
public record WikiDetailVO(
		@Schema(description = "词条摘要", requiredMode = Schema.RequiredMode.REQUIRED) WikiSummaryVO summary,
		@Schema(description = "词条正文与来源", requiredMode = Schema.RequiredMode.REQUIRED) WikiDefinitionVO definition,
		@Schema(description = "不可变来源，普通词条为空", nullable = true) WikiOriginVO origin) {

	/**
	 * @param item 服务返回的知识详情
	 * @return 接口视图
	 */
	public static WikiDetailVO from(WikiDetailDTO item) {
		return new WikiDetailVO(WikiSummaryVO.from(item.summary()), WikiDefinitionVO.from(item.definition()),
				WikiOriginVO.from(item.origin()));
	}
}
