package io.ontoaxis.wiki.dto;

import java.util.List;

/**
 * 词条内容。
 *
 * @param title 词条标题
 * @param topic 目录主题
 * @param category 知识类别
 * @param body Markdown 正文
 * @param aliases 检索别名
 * @param scope 适用范围
 * @param source 来源说明
 * @param validFrom 生效日期，空串为不限
 * @param validUntil 到期日期，空串为不限
 * @param references 相关资源
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiDefinitionDTO(String title, String topic, String category, String body, List<String> aliases,
		String scope, String source, String validFrom, String validUntil, List<WikiReferenceDTO> references) {

	/** 固定别名和资源引用。 */
	public WikiDefinitionDTO {
		aliases = List.copyOf(aliases);
		references = List.copyOf(references);
	}
}
