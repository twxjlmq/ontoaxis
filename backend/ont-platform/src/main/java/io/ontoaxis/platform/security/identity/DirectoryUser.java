package io.ontoaxis.platform.security.identity;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 身份平台用户只读快照。
 *
 * @param id 稳定用户ID
 * @param username 登录名
 * @param displayName 展示名
 * @param enabled 当前启用状态
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "身份平台用户只读快照。")
public record DirectoryUser(@Schema(description = "稳定用户ID", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "登录名", requiredMode = Schema.RequiredMode.REQUIRED) String username,
		@Schema(description = "展示名", requiredMode = Schema.RequiredMode.REQUIRED) String displayName,
		@Schema(description = "当前启用状态", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled) {
}
