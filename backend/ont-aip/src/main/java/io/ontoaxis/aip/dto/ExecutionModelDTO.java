package io.ontoaxis.aip.dto;

/**
 * 模型实际计量
 *
 * @param model 模型
 * @param calls 调用数
 * @param reported 完整计量数
 * @param inputTokens 输入计量
 * @param outputTokens 输出计量
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionModelDTO(String model, long calls, long reported, long inputTokens, long outputTokens) {
}
