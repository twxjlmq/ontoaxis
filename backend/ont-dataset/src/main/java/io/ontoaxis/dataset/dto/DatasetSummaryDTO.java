package io.ontoaxis.dataset.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 数据集目录项。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetSummaryDTO(String id, String name, String category, String grain, String description, String owner,
		long currentVersion, long latestVersion, long version, String outputId, RecordAuditDTO audit) {
}
