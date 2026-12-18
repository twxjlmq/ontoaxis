package io.ontoaxis.object.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * 范围内已提交业务事件和投影的进度。
 *
 * @param id 负责人范围内部标识
 * @param head 当前提交进度
 * @param generation 当前可读代号，可空
 * @param progress 在线确认进度
 * @param building 正在重建的隔离代号，可空
 * @param buildProgress 重建进度
 * @param confirmedAt 最近确认时间，可空
 * @param attempts 连续失败次数
 * @param lease 领取令牌，可空
 * @param retired 待清理的旧代号，可空
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphCheckpointDTO(UUID id, long head, UUID generation, long progress, UUID building, long buildProgress,
		Instant confirmedAt, int attempts, UUID lease, UUID retired) {
	/**
	 * @return 正在投递的隔离目标
	 */
	public UUID target() {
		return building != null ? building : generation;
	}

	/**
	 * @return 此次投影已确认的游标
	 */
	public long cursor() {
		return building != null ? buildProgress : progress;
	}

	/**
	 * @return 是否已追平当前事实
	 */
	public boolean current() {
		return generation != null && progress == head;
	}
}
