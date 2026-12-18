package io.ontoaxis.dataconnection.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 个人目录的树节点快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record SourceFolderDTO(String id, String parentId, String name, long version, RecordAuditDTO audit) {
}
