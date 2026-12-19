package io.ontoaxis.wiki.dto;

/**
 * 授权后交付的知识摘录。
 *
 * @param id 词条标识
 * @param release 生效发布版本
 * @param title 标题
 * @param excerpt 截断后的正文
 * @param keywordRank 关键词排名，未命中为零
 * @param vectorRank 向量排名，未命中为零
 * @param chunk 分块序号，未分块为零
 * @param page PDF 页码，普通文本为零
 * @param start 摘录起点，从零开始的原文码点
 * @param end 摘录结束边界，不含该位置
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiHitDTO(String id, long release, String title, String excerpt, int keywordRank, int vectorRank,
		int chunk, int page, int start, int end) {
	@Override
	public String toString() {
		return "WikiHitDTO[redacted]";
	}
}
