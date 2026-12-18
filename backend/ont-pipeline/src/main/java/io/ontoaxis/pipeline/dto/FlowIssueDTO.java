package io.ontoaxis.pipeline.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 质量问题。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowIssueDTO(String id, long release, String nodeId, String reason, String runId, Instant createdAt,
		RecordAuditDTO audit) {
}
