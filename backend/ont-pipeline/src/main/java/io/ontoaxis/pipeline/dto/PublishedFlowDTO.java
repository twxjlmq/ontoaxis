package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 不可变的部署快照及其稳定来源标识。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record PublishedFlowDTO(FlowDetailDTO flow, List<FlowInputDTO> inputs) {
}
