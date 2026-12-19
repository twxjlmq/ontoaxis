package io.ontoaxis.wiki.dto;

/**
 * 知识详情。
 *
 * @param summary 词条摘要
 * @param definition 词条正文与来源
 * @param origin 不可变来源，普通词条为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiDetailDTO(WikiSummaryDTO summary, WikiDefinitionDTO definition, WikiOriginDTO origin) {

	/**
	 * @param summary 词条摘要
	 * @param definition 手工编写的内容
	 */
	public WikiDetailDTO(WikiSummaryDTO summary, WikiDefinitionDTO definition) {
		this(summary, definition, null);
	}
}
