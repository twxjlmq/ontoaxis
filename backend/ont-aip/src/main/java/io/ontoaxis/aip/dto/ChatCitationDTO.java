package io.ontoaxis.aip.dto;

/**
 * 生效知识依据。
 *
 * @param id 词条标识
 * @param release 发布序号
 * @param title 标题
 * @param source 来源摘要
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatCitationDTO(String id, long release, String title, String source) {
}
