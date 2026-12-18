package io.ontoaxis.dataset.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 读取记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetRunDTO(String id, long revision, String purpose, String scope, String status, Instant startedAt,
		int rowCount, boolean truncated, String report, String retryOf, RecordAuditDTO audit) {
}
