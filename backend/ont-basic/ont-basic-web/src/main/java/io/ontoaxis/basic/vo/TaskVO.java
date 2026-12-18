package io.ontoaxis.basic.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.web.dto.TaskDTO;
import io.ontoaxis.web.task.TaskState;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 本人的后台任务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "后台任务及可用操作")
public record TaskVO(@Schema(description = "跟踪标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "任务类型", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED) TaskState state,
		@Schema(description = "阶段", requiredMode = Schema.RequiredMode.REQUIRED) String stage,
		@Schema(description = "进度百分比", requiredMode = Schema.RequiredMode.REQUIRED) int progress,
		@Schema(description = "执行次数", requiredMode = Schema.RequiredMode.REQUIRED) int attempt,
		@Schema(description = "版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
		@Schema(description = "开始时间", nullable = true) Instant startedAt,
		@Schema(description = "结束时间", nullable = true) Instant finishedAt,
		@Schema(description = "更新时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(description = "错误码", nullable = true) String errorCode,
		@Schema(description = "结果摘要", nullable = true) String result,
		@Schema(description = "日志", nullable = true) String history,
		@Schema(description = "可申请终止", requiredMode = Schema.RequiredMode.REQUIRED) boolean canCancel,
		@Schema(description = "可重试", requiredMode = Schema.RequiredMode.REQUIRED) boolean canRetry,
		@Schema(description = "任务提交信息", nullable = true) RecordAuditDTO audit) {
	/** 映射经身份过滤的运行摘要。 */
	public static TaskVO fromDTO(TaskDTO task) {
		return new TaskVO(task.id(), task.name(), task.state(), task.stage(), task.progress(), task.attempt(),
				task.version(), task.createdAt(), task.startedAt(), task.finishedAt(), task.updatedAt(),
				task.errorCode(), task.result(), task.history(), task.canCancel(), task.canRetry(), task.audit());
	}
}
