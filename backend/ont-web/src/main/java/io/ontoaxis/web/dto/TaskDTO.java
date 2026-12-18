package io.ontoaxis.web.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.web.task.TaskState;

/**
 * 当前用户可见的元数据，日志仅在详情中返回。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record TaskDTO(String id, String name, TaskState state, String stage, int progress, int attempt, long version,
		Instant createdAt, Instant startedAt, Instant finishedAt, Instant updatedAt, String errorCode, String result,
		String history, boolean canCancel, boolean canRetry, RecordAuditDTO audit) {
}
