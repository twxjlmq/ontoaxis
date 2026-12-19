package io.ontoaxis.access.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 应用最近调用。
 *
 * @param tool 调用工具
 * @param status 调用结果
 * @param durationMs 耗时毫秒
 * @param createdAt 调用时间
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "应用最近调用")
public record MachineMcpCallVO(@Schema(description = "调用工具", requiredMode = Schema.RequiredMode.REQUIRED) String tool,
		@Schema(description = "调用结果", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long durationMs,
		@Schema(description = "调用时间", requiredMode = Schema.RequiredMode.REQUIRED) String createdAt) {
}
