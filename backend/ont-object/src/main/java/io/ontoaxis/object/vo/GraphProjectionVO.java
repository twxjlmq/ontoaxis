package io.ontoaxis.object.vo;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.object.dto.GraphProjectionDTO;

/**
 * 当前负责人范围内的图库状态。
 *
 * @param enabled 是否已启用
 * @param status 投影状态 DISABLED、BUILDING、READY、LAGGING、FAILED 或 UNAVAILABLE
 * @param pending 待确认事件数
 * @param updatedAt 最近确认时间，可空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "当前负责人范围内的图库状态")
public record GraphProjectionVO(
		@Schema(description = "是否已启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "投影状态 DISABLED、BUILDING、READY、LAGGING、FAILED 或 UNAVAILABLE",
				requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "待确认事件数", requiredMode = Schema.RequiredMode.REQUIRED) long pending,
		@Schema(description = "最近确认时间，可空", nullable = true) Instant updatedAt) {
	/**
	 * @param value 已授权的业务结果
	 * @return 对外展示信息
	 */
	public static GraphProjectionVO from(GraphProjectionDTO value) {
		return new GraphProjectionVO(value.enabled(), value.status(), value.pending(), value.updatedAt());
	}
}
