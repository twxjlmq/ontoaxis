package io.ontoaxis.dataset.dto;

import io.ontoaxis.pipeline.dto.FlowFieldLineageDTO;

/**
 * 数据集固定版本字段及其值来源。
 *
 * @param type 输出类型
 * @param lineage 固定输出的字段依赖
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetFieldLineageDTO(String type, FlowFieldLineageDTO lineage) {
}
