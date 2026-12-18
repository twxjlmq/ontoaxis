package io.ontoaxis.dataconnection.vo;

import java.time.Instant;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 接口执行结果。
 *
 * @param responseJson 实时预览响应，已保存结果为空串
 * @param recordsJson 提取后的记录数组
 * @param recordCount 记录数量
 * @param syncedAt 保存时间，实时预览为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "接口执行结果")
public record ApiEndpointResultVO(
		@Schema(description = "实时预览响应，已保存结果为空串", requiredMode = Schema.RequiredMode.REQUIRED) String responseJson,
		@Schema(description = "提取后的记录数组", requiredMode = Schema.RequiredMode.REQUIRED) String recordsJson,
		@Schema(description = "记录数量", requiredMode = Schema.RequiredMode.REQUIRED) int recordCount,
		@Schema(description = "保存时间，实时预览为空", nullable = true) Instant syncedAt) {
	/**
	 * 转换预览及同步结果。
	 * @param result 服务层返回的记录
	 * @return 接口响应
	 */
	public static ApiEndpointResultVO fromDTO(ApiEndpointResultDTO result) {
		return new ApiEndpointResultVO(result.responseJson(), result.recordsJson(), result.recordCount(),
				result.syncedAt());
	}

	@Override
	public String toString() {
		return "ApiEndpoint[redacted]";
	}
}
