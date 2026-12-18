package io.ontoaxis.object.dto;

import java.time.Instant;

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
public record GraphProjectionDTO(boolean enabled, String status, long pending, Instant updatedAt) {
}
