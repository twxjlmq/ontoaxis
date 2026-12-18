package io.ontoaxis.pipeline.dto;

/**
 * 逻辑字段及可追溯的原始列或计算节点。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowFieldDTO(String name, String type, String origin) {
}
