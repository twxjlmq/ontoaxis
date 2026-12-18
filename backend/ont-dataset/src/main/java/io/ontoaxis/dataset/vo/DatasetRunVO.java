package io.ontoaxis.dataset.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataset.dto.DatasetRunDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 读取记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "读取记录")
public record DatasetRunVO(@Schema(description = "执行标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "定义版本", requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@Schema(description = "读取用途", requiredMode = Schema.RequiredMode.REQUIRED) String purpose,
		@Schema(description = "读取范围", requiredMode = Schema.RequiredMode.REQUIRED) String scope,
		@Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "读取时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "返回行数", requiredMode = Schema.RequiredMode.REQUIRED) int rowCount,
		@Schema(description = "是否截断", requiredMode = Schema.RequiredMode.REQUIRED) boolean truncated,
		@Schema(description = "质量摘要或错误码", requiredMode = Schema.RequiredMode.REQUIRED) String report,
		@Schema(description = "原运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String retryOf,
		@Schema(description = "记录审计信息", nullable = true) RecordAuditDTO audit) {
	/** 仅返回展示所需的字段。 */
	public static DatasetRunVO from(DatasetRunDTO item) {
		return new DatasetRunVO(item.id(), item.revision(), item.purpose(), item.scope(), item.status(),
				item.startedAt(), item.rowCount(), item.truncated(), item.report(), item.retryOf(), item.audit());
	}
}
