package io.ontoaxis.pipeline.dto;

/**
 * 固定规则版本所依赖的来源身份与有序结构。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowInputDTO(String sourceId, String tableId, long sourceVersion, String fingerprint) {
}
