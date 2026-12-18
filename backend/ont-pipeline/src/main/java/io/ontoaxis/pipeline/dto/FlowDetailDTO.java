package io.ontoaxis.pipeline.dto;

import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 管道详情。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowDetailDTO(String id, String name, String description, long version, long publishedVersion,
		List<FlowNodeDTO> nodes, RecordAuditDTO audit) {
}
