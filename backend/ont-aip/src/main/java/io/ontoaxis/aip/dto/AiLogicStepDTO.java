package io.ontoaxis.aip.dto;

/**
 * AI 函数单步调试结果。
 *
 * @param name 变量名
 * @param kind 步骤类型
 * @param value 返回值
 * @param elapsedMs 耗时毫秒
 * @author 乌草坡
 * @since 0.1.0
 */
public record AiLogicStepDTO(String name, String kind, String value, long elapsedMs) {
	@Override
	public String toString() {
		return "AiLogicStepDTO[redacted]";
	}
}
