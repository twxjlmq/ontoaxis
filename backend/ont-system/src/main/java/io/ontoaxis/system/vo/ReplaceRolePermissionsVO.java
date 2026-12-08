package io.ontoaxis.system.vo;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 角色权限修改请求。
 *
 * @param permissionCodes 完整替换的已注册权限集合
 * @param version 客户端读取的角色版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "角色权限修改请求。")
public record ReplaceRolePermissionsVO(
		@Schema(description = "完整替换的已注册权限集合", requiredMode = Schema.RequiredMode.REQUIRED) List<String> permissionCodes,
		@Schema(description = "客户端读取的角色版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version) {
}
