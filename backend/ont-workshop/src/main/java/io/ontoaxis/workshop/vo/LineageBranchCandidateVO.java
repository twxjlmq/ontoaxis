package io.ontoaxis.workshop.vo;

import io.ontoaxis.workshop.dto.LineageBranchCandidateDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 工作稿中存在新发布版本的函数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "工作稿中存在新发布版本的函数")
public record LineageBranchCandidateVO(
		@Schema(description = "资源类型，WORKSHOP 或 AUTOMATION", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "资源标识", requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Schema(description = "工作稿版本", requiredMode = Schema.RequiredMode.REQUIRED) long baseVersion,
		@Schema(description = "函数标识", requiredMode = Schema.RequiredMode.REQUIRED) String functionId,
		@Schema(description = "当前绑定版本", requiredMode = Schema.RequiredMode.REQUIRED) long fromVersion,
		@Schema(description = "目标发布版本", requiredMode = Schema.RequiredMode.REQUIRED) long toVersion,
		@Schema(description = "是否与当前签名兼容", requiredMode = Schema.RequiredMode.REQUIRED) boolean compatible,
		@Schema(description = "兼容性说明", requiredMode = Schema.RequiredMode.REQUIRED) String reason) {

	/**
	 * @param item 已核对的候选升级
	 * @return 兼容性说明
	 */
	public static LineageBranchCandidateVO from(LineageBranchCandidateDTO item) {
		return new LineageBranchCandidateVO(item.kind(), item.resourceId(), item.baseVersion(), item.functionId(),
				item.fromVersion(), item.toVersion(), item.compatible(), item.reason());
	}
}
