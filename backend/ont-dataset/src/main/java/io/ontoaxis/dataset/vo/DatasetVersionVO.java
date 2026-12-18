package io.ontoaxis.dataset.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataset.dto.DatasetVersionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 不可变定义版本摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "不可变定义版本摘要")
public record DatasetVersionVO(@Schema(description = "版本号", requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@Schema(description = "部署时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant publishedAt,
		@Schema(description = "管道名", requiredMode = Schema.RequiredMode.REQUIRED) String flowName,
		@Schema(description = "管道版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "记录审计信息", nullable = true) RecordAuditDTO audit) {
	/** 仅返回展示所需的字段。 */
	public static DatasetVersionVO from(DatasetVersionDTO item, boolean upstream) {
		return new DatasetVersionVO(item.revision(), item.publishedAt(), upstream ? item.flowName() : "",
				upstream ? item.release() : 0, item.audit());
	}
}
