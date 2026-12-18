package io.ontoaxis.dataconnection.dto;

import java.time.Instant;

/**
 * 预览或提取结果。
 *
 * @param responseJson 实时预览响应，已保存结果为空串
 * @param recordsJson 提取后的记录数组
 * @param recordCount 记录数量
 * @param syncedAt 保存时间，实时预览为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record ApiEndpointResultDTO(String responseJson, String recordsJson, int recordCount, Instant syncedAt) {
	@Override
	public String toString() {
		return "ApiEndpoint[redacted]";
	}
}
