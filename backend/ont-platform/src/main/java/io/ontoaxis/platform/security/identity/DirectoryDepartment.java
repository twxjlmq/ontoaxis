package io.ontoaxis.platform.security.identity;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 根群组内部门只读快照。
 *
 * @param id 稳定群组ID
 * @param parentId 直接父部门，根为空
 * @param name 部门名称
 * @param path 展示路径
 * @param hasChildren 是否存在直接子部门
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "根群组内部门只读快照。")
public record DirectoryDepartment(
		@Schema(description = "稳定群组ID", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "直接父部门，根为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String parentId,
		@Schema(description = "部门名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "展示路径", requiredMode = Schema.RequiredMode.REQUIRED) String path,
		@Schema(description = "是否存在直接子部门", requiredMode = Schema.RequiredMode.REQUIRED) boolean hasChildren) {
}
