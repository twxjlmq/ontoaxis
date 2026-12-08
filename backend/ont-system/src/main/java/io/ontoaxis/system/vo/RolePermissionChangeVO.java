package io.ontoaxis.system.vo;

import java.util.List;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 页面授权差量请求。
 *
 * @param grantedPermissionCodes 本次新增的权限编码
 * @param revokedPermissionCodes 本次撤销的权限编码
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "页面授权差量请求。")
public record RolePermissionChangeVO(
		@Schema(description = "本次新增的权限编码",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull List<String> grantedPermissionCodes,
		@Schema(description = "本次撤销的权限编码",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull List<String> revokedPermissionCodes) {
}
