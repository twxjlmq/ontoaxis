package io.ontoaxis.wiki.dto;

/**
 * 已复核的检索结果摘录，不包含全文及内部审计信息。
 *
 * @param title 词条标题
 * @param passage 正文摘录及其原文位置
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiSnippetDTO(String title, WikiPassageDTO passage) {
	@Override
	public String toString() {
		return "WikiSnippetDTO[redacted]";
	}
}
