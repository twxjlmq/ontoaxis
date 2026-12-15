package io.ontoaxis.basic.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 角色授予来源。
 *
 * @param name 角色名称
 * @param direct 直接分配
 * @param groupId 来源群组标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "角色授予来源")
public record DirectoryGrantVO(@Schema(description = "角色名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "直接分配", requiredMode = Schema.RequiredMode.REQUIRED) boolean direct,
		@Schema(description = "来源群组标识", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String groupId) {

}
