package io.ontoaxis.dataset.dto;

import java.time.Instant;

/**
 * 批次读取检查摘要，仅包含行数和规则判断，不带业务数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetQualityReportDTO(String id, long revision, long ruleVersion, int rowCount, String status,
		String reason, Instant startedAt) {
}
