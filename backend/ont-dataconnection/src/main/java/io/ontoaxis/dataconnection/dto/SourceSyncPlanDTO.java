package io.ontoaxis.dataconnection.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 远程来源的定时同步摘要。
 *
 * @param available 服务端调度开关
 * @param enabled 是否启用定时同步
 * @param intervalMinutes 同步间隔分钟数
 * @param nextRun 下次执行时间，未设置为空串
 * @param lastRun 最近触发时间，未执行为空串
 * @param outcome 最近结果或暂停原因
 * @param version 计划版本
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record SourceSyncPlanDTO(boolean available, boolean enabled, int intervalMinutes, String nextRun, String lastRun,
		String outcome, long version, RecordAuditDTO audit) {
}
