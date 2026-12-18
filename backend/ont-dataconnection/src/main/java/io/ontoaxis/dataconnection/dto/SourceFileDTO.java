package io.ontoaxis.dataconnection.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.entity.SourceFileState;

/**
 * 文件管理摘要，不包含隔离区位置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record SourceFileDTO(String id, String name, String originalName, String folderId, long size, String sha256,
		SourceFileState state, long version, boolean removable, RecordAuditDTO audit) {
}
