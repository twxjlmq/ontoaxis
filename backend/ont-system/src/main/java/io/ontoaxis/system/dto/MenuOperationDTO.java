package io.ontoaxis.system.dto;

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
public record MenuOperationDTO(String operationTypeId, String name, String permissionCode, Boolean enabled,
		Integer sortOrder) {
}
