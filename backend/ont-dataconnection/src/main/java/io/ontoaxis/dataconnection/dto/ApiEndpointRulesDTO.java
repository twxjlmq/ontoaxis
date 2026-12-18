package io.ontoaxis.dataconnection.dto;

import java.util.Map;

/**
 * 非敏感接口规则。
 *
 * @param query 非敏感查询参数
 * @param body POST 请求 JSON，GET 使用空串
 * @param recordsPath 结果集 JSON Pointer，空串表示根
 * @param fields 输出名称到单条记录 JSON Pointer 的映射
 * @param pagination 自动分页设置，省略或为空时执行单次请求
 * @author 乌草坡
 * @since 0.1.0
 */
public record ApiEndpointRulesDTO(Map<String, String> query, String body, String recordsPath,
		Map<String, String> fields, ApiEndpointPaginationDTO pagination) {
	/**
	 * 单页请求沿用现有提取规则。
	 * @param query 非敏感查询参数
	 * @param body POST 请求 JSON，GET 使用空串
	 * @param recordsPath 结果集 JSON Pointer
	 * @param fields 输出名称到记录字段的映射
	 */
	public ApiEndpointRulesDTO(Map<String, String> query, String body, String recordsPath, Map<String, String> fields) {
		this(query, body, recordsPath, fields, null);
	}

	@Override
	public String toString() {
		return "ApiEndpoint[redacted]";
	}
}
