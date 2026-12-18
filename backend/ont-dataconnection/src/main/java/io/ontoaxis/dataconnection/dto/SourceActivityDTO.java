package io.ontoaxis.dataconnection.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 数据源活动摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record SourceActivityDTO(String id, String action, String actor, String detail, boolean success, long elapsedMs,
		long sourceVersion, Instant occurredAt, RecordAuditDTO audit) {
}
