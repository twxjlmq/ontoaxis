package io.ontoaxis.wiki.dto;

/**
 * 本次提炼结果。
 *
 * @param article 可见的原词条或新草稿
 * @param duplicate 是否复用同一来源
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiCandidateResultDTO(WikiDetailDTO article, boolean duplicate) {
}
