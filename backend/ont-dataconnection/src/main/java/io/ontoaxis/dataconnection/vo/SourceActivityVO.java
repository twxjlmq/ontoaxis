package io.ontoaxis.dataconnection.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.SourceActivityDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 数据源操作或检查记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据源操作或检查记录")
public record SourceActivityVO(@Schema(description = "记录标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "操作名称", requiredMode = Schema.RequiredMode.REQUIRED) String action,
		@Schema(description = "操作人", requiredMode = Schema.RequiredMode.REQUIRED) String actor,
		@Schema(description = "操作摘要", requiredMode = Schema.RequiredMode.REQUIRED) String detail,
		@Schema(description = "操作结果", requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
		@Schema(description = "检查耗时（毫秒）", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "操作时的数据源版本", requiredMode = Schema.RequiredMode.REQUIRED) long sourceVersion,
		@Schema(description = "发生时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant occurredAt,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/** 转换为仅含展示信息的活动记录。 */
	public static SourceActivityVO fromDTO(SourceActivityDTO row) {
		return new SourceActivityVO(row.id(), row.action(), row.actor(), row.detail(), row.success(), row.elapsedMs(),
				row.sourceVersion(), row.occurredAt(), row.audit());
	}
}
