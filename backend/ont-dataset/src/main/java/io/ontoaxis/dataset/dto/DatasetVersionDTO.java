package io.ontoaxis.dataset.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 不可变定义版本摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetVersionDTO(long revision, Instant publishedAt, String flowName, long release,
		RecordAuditDTO audit) {
}
