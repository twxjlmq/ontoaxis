package io.ontoaxis.core.security.identity;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 身份平台用户只读快照。
 *
 * @param id 稳定用户ID
 * @param username 登录名
 * @param displayName 展示名
 * @param enabled 当前启用状态
 * @param audit 本地身份记录创建和变更信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "身份平台用户只读快照。")
public record DirectoryUser(@Schema(description = "稳定用户ID", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "登录名", requiredMode = Schema.RequiredMode.REQUIRED) String username,
		@Schema(description = "展示名", requiredMode = Schema.RequiredMode.REQUIRED) String displayName,
		@Schema(description = "当前启用状态", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "本地身份记录审计信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * @param id 用户标识
	 * @param username 登录名
	 * @param displayName 展示名
	 * @param enabled 是否启用
	 */
	public DirectoryUser(String id, String username, String displayName, boolean enabled) {
		this(id, username, displayName, enabled, null);
	}

}
