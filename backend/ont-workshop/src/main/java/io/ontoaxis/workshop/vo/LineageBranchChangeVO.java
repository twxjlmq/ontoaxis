package io.ontoaxis.workshop.vo;

import io.ontoaxis.workshop.dto.LineageBranchChangeDTO;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 一条工作稿函数引用变更。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "一条工作稿函数引用变更")
public record LineageBranchChangeVO(
		@NotBlank @Size(max = 16) @Schema(description = "资源类型，WORKSHOP 或 AUTOMATION",
				requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@NotBlank @Size(max = 36) @Schema(description = "资源标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Positive @Schema(description = "工作稿版本", requiredMode = Schema.RequiredMode.REQUIRED) long baseVersion,
		@NotBlank @Size(max = 36) @Schema(description = "函数标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String functionId,
		@Positive @Schema(description = "当前绑定版本", requiredMode = Schema.RequiredMode.REQUIRED) long fromVersion,
		@Positive @Schema(description = "目标发布版本", requiredMode = Schema.RequiredMode.REQUIRED) long toVersion) {

	/**
	 * @return 已完成输入约束检查的变更
	 */
	public LineageBranchChangeDTO toDTO() {
		return new LineageBranchChangeDTO(kind, resourceId, baseVersion, functionId, fromVersion, toVersion);
	}

	/**
	 * @param item 已保存的变更
	 * @return 变更清单项
	 */
	public static LineageBranchChangeVO from(LineageBranchChangeDTO item) {
		return new LineageBranchChangeVO(item.kind(), item.resourceId(), item.baseVersion(), item.functionId(),
				item.fromVersion(), item.toVersion());
	}
}
