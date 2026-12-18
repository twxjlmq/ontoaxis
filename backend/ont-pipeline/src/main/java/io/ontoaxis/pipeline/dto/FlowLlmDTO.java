package io.ontoaxis.pipeline.dto;

/**
 * 随管道版本保存的模型及指令，输入字段和结果名沿用节点的 fields 与 target。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowLlmDTO(String providerId, long version, String model, String prompt) {
}
