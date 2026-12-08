package io.ontoaxis.system.vo;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 创建角色请求。
 *
 * @param code 可选稳定编码，缺省或空白时自动生成
 * @param name 角色显示名称
 * @param enabled 初始启用状态
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "创建角色请求。")
public record CreateRoleVO(
		@Schema(description = "可选稳定编码，缺省或空白时自动生成", requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				example = "dataset_editor") String code,
		@Schema(description = "角色显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "初始启用状态", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled) {
}
