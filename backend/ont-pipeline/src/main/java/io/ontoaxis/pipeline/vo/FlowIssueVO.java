package io.ontoaxis.pipeline.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.pipeline.dto.FlowIssueDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 质量问题。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "质量问题")
public record FlowIssueVO(@Schema(description = "问题标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "出错版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "规则节点", requiredMode = Schema.RequiredMode.REQUIRED) String nodeId,
		@Schema(description = "受控原因", requiredMode = Schema.RequiredMode.REQUIRED) String reason,
		@Schema(description = "原运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String runId,
		@Schema(description = "发现时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
		@Schema(description = "记录审计信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * @param row 服务结果
	 * @return 向当前用户展示的内容
	 */
	public static FlowIssueVO fromDTO(FlowIssueDTO row) {
		return new FlowIssueVO(row.id(), row.release(), row.nodeId(), row.reason(), row.runId(), row.createdAt(),
				row.audit());
	}
}
