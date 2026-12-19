package io.ontoaxis.aip.dto;

import java.util.Map;

/**
 * 已发布标量函数的可调用签名，不返回表达式和测试用例。
 *
 * @param functionId 函数标识
 * @param version 发布序号
 * @param name 名称
 * @param inputs 参数名及类型
 * @param outputType 返回类型
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpFunctionSignatureDTO(String functionId, long version, String name, Map<String, String> inputs,
		String outputType) {
}
