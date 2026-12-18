package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 管道规则图。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record SaveFlowDTO(String name, String description, long version, List<FlowNodeDTO> nodes) {
}
