package io.ontoaxis.pipeline.dto;

/**
 * 状态映射、关联键对或输出列映射。输出节点按列表顺序将上游字段 from 映射到输出名 to。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowMappingDTO(String from, String to) {
}
