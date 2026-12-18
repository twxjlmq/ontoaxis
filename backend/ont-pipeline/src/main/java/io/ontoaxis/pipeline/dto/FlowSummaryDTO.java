package io.ontoaxis.pipeline.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 管道摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowSummaryDTO(String id, String name, String description, long version, long publishedVersion,
		RecordAuditDTO audit) {
}
