package io.ontoaxis.system.vo;

import java.util.List;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 权限增量请求。
 *
 * @param permissionCodes 待新增或撤销的权限编码
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "权限增量请求。")
public record RolePermissionDeltaVO(@Schema(description = "待新增或撤销的权限编码",
		requiredMode = Schema.RequiredMode.REQUIRED) @NotNull List<String> permissionCodes) {
}
