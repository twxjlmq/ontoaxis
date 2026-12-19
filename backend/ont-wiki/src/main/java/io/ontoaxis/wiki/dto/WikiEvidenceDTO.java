package io.ontoaxis.wiki.dto;

/**
 * 来源引用的正式知识。
 *
 * @param id 知识标识
 * @param release 发布序号
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiEvidenceDTO(String id, long release) {
}
