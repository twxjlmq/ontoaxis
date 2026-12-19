package io.ontoaxis.aip.dto;

/**
 * 已发布标量函数的只读结果。
 *
 * @param functionId 函数标识
 * @param version 函数发布版本
 * @param value 最终输出文本
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpFunctionResultDTO(String functionId, long version, String value) {

	@Override
	public String toString() {
		return "McpFunctionResultDTO[redacted]";
	}
}
