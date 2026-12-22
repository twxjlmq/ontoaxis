package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 对象类型目录摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectTypeSummaryDTO(String id, String code, String name, String description, String owner, long version,
		long publishedVersion, String status, String visibility, String icon, String color, RecordAuditDTO audit,
		boolean syncing) {
}
