package io.ontoaxis.workshop.vo;

import java.util.List;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.workshop.dto.LineageBranchDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 工作流分支。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "工作流分支")
public record LineageBranchVO(@Schema(description = "分支标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "分支名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "分支版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "DRAFT、PROPOSED、DISCARDED 或 MERGED",
				requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "变更清单", requiredMode = Schema.RequiredMode.REQUIRED) List<LineageBranchChangeVO> changes,
		@Schema(description = "审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param item 已保存的分支
	 * @return 分支及提案状态
	 */
	public static LineageBranchVO from(LineageBranchDTO item) {
		return new LineageBranchVO(item.id(), item.name(), item.version(), item.status(),
				item.changes().stream().map(LineageBranchChangeVO::from).toList(), item.audit());
	}
}
