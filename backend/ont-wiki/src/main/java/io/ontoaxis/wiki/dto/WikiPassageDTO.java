package io.ontoaxis.wiki.dto;

/**
 * 片段位置按原始正文的 Unicode 码点计算，页码行不属于片段。
 *
 * @param start 起始位置，从零开始
 * @param end 结束位置，不含该位置
 * @param page PDF 页码，普通文本为零
 * @param text 片段原文
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiPassageDTO(int start, int end, int page, String text) {
	@Override
	public String toString() {
		return "WikiPassageDTO[redacted]";
	}
}
