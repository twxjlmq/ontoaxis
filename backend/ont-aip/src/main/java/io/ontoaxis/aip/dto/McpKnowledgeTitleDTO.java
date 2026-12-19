package io.ontoaxis.aip.dto;

/**
 * 仅包含生效标题与引用标识，正文按需单独获取。
 *
 * @param id 词条标识
 * @param release 生效发布序号
 * @param title 标题
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpKnowledgeTitleDTO(String id, long release, String title) {
}
