package io.ontoaxis.system.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 修改角色请求。
 *
 * @param name 修改后的角色显示名称
 * @param enabled 目标启用状态
 * @param version 客户端读取的角色版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "修改角色请求。")
public record UpdateRoleVO(@Schema(description = "修改后的角色显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "目标启用状态", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(description = "客户端读取的角色版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version) {
}
