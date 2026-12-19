package io.ontoaxis.workshop.dto;

import java.util.List;
import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 工作流分支。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageBranchDTO(String id, String name, long version, String status,
		List<LineageBranchChangeDTO> changes, RecordAuditDTO audit) {

}
