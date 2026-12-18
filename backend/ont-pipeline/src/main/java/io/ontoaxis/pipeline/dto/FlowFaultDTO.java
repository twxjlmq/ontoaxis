package io.ontoaxis.pipeline.dto;

/**
 * 可保存的质量问题定位信息。只含节点标识与受控描述。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowFaultDTO(String nodeId, String reason) {
}
