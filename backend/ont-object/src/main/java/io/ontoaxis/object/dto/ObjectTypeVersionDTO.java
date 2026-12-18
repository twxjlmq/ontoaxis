package io.ontoaxis.object.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 不可变对象类型版本摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectTypeVersionDTO(long release, Instant publishedAt, String datasetId, long revision,
		RecordAuditDTO audit) {
}
