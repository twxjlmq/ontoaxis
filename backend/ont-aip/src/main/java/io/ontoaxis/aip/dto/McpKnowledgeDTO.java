package io.ontoaxis.aip.dto;

/**
 * 当前生效且已授权的知识正文。
 *
 * @param id 词条标识
 * @param release 发布版本
 * @param title 词条标题
 * @param body 正文前四千字
 * @param truncated 正文是否截短
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpKnowledgeDTO(String id, long release, String title, String body, boolean truncated) {

	@Override
	public String toString() {
		return "McpKnowledgeDTO[redacted]";
	}
}
