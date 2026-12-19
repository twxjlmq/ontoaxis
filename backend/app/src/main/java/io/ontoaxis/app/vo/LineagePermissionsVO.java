package io.ontoaxis.app.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 工作流权限分析，仅包含查询者有权查看的节点。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "工作流权限分析，仅包含查询者有权查看的节点")
public record LineagePermissionsVO(
		@Schema(description = "是否检查本人", requiredMode = Schema.RequiredMode.REQUIRED) boolean self,
		@Schema(description = "身份是否启用且未暂停", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "节点可见性", requiredMode = Schema.RequiredMode.REQUIRED) List<LineageNodeAccessVO> nodes,
		@Schema(description = "指定动作的提交条件诊断") LineageActionAccessVO action) {
}
