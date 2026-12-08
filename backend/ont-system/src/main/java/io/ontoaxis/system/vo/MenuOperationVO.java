package io.ontoaxis.system.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.ontoaxis.system.dto.MenuOperationDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 提交菜单中的操作类型与功能权限绑定，操作语义编码由服务端解析。
 *
 * @param operationTypeId 类型ID
 * @param name 菜单中操作名称
 * @param permissionCode 已实现后端能力
 * @param enabled 菜单操作状态
 * @param sortOrder 同级排序值
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "提交菜单中的操作类型与功能权限绑定，操作语义编码由服务端解析。")
public record MenuOperationVO(
		@Schema(description = "类型ID",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 36) String operationTypeId,
		@Schema(description = "菜单中操作名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "已实现后端能力",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 128) String permissionCode,
		@Schema(description = "菜单操作状态", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(description = "同级排序值",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(0) @Max(100000) Integer sortOrder) {

	/**
	 * 转换为服务层传输对象，不携带HTTP绑定职责。
	 * @return 保持字段语义的业务输入
	 */
	public MenuOperationDTO toDTO() {
		return new MenuOperationDTO(operationTypeId, name, permissionCode, enabled, sortOrder);
	}
}
