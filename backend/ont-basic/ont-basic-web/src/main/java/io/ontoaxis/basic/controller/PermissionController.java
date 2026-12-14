package io.ontoaxis.basic.controller;

import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.ListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配代码注册权限目录的查询的HTTP请求，响应禁止缓存。
 * <p>
 * 入口拦截执行功能和目标授权，业务服务负责数据与事务。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "permission", description = "适配代码注册权限目录的查询的HTTP请求，响应禁止缓存。")
@RestController
@RequestMapping("/api/system/permission")
public class PermissionController {

	private final PermissionCatalogService permissionCatalogService;

	/**
	 * 创建代码注册权限目录的查询控制器。
	 * @param permissionCatalogService 当前应用已注册的权限目录
	 */
	public PermissionController(PermissionCatalogService permissionCatalogService) {
		this.permissionCatalogService = permissionCatalogService;
	}

	/**
	 * 执行权限目录查询用例。
	 * @return 用例执行结果
	 */
	@Operation(operationId = "permissionList", summary = "执行权限目录查询用例。")
	@GetMapping("/list")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权")
	public ListResponse<PermissionDefinition> list() {
		return ListResponse.success(this.permissionCatalogService.findDefinitions());
	}

}
