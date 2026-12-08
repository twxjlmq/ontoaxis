package io.ontoaxis.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 表示菜单配置中的操作语义与实际后端能力绑定，不重写服务端授权规则。
 *
 * @param operationTypeId 类型稳定标识
 * @param operationCode 服务端解析的语义编码
 * @param name 操作展示名称
 * @param permissionCode 后端实际能力
 * @param enabled 当前菜单操作状态
 * @param sortOrder 同级排序值
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "表示菜单配置中的操作语义与实际后端能力绑定，不重写服务端授权规则。")
public record MenuOperationBindingDTO(
		@Schema(description = "类型稳定标识", requiredMode = Schema.RequiredMode.REQUIRED) String operationTypeId,
		@Schema(description = "服务端解析的语义编码", requiredMode = Schema.RequiredMode.REQUIRED) String operationCode,
		@Schema(description = "操作展示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "后端实际能力", requiredMode = Schema.RequiredMode.REQUIRED) String permissionCode,
		@Schema(description = "当前菜单操作状态", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "同级排序值", requiredMode = Schema.RequiredMode.REQUIRED) int sortOrder) {
}
