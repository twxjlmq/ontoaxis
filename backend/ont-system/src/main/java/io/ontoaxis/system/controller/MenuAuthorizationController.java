package io.ontoaxis.system.controller;

import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.ListResponse;
import io.ontoaxis.system.capability.RolePermissions;
import io.ontoaxis.system.service.MenuAuthorizationService;
import io.ontoaxis.system.vo.AuthorizationMenuVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 为角色授权提供菜单权限目录，协议路径归访问管理，数据始终由系统模块拥有。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "menuAuthorization", description = "为角色授权提供菜单权限目录，协议路径归访问管理，数据始终由系统模块拥有。")
@RestController
@RequestMapping("/api/system/authorization-menu")
public class MenuAuthorizationController {

	private final MenuAuthorizationService menuAuthorizationService;

	/** 创建适配器。 @param menuAuthorizationService 完整授权目录 */
	public MenuAuthorizationController(MenuAuthorizationService menuAuthorizationService) {
		this.menuAuthorizationService = menuAuthorizationService;
	}

	/** 读取授权菜单。 @return 不缓存的完整目录 */
	@Operation(operationId = "menuAuthorizationList", summary = "读取授权菜单。 @return 不缓存的完整目录")
	@GetMapping("/list")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权")
	public ListResponse<AuthorizationMenuVO> list() {
		return ListResponse.success(this.menuAuthorizationService.findAuthorizationMenus()
			.stream()
			.map(menu -> new AuthorizationMenuVO(menu.id(), menu.parentId(), menu.name(), menu.menuType(), menu.icon(),
					menu.entryCode(), menu.requiredPermissions(), menu.routePath(), menu.accessPermissionCode(),
					menu.operations()))
			.toList());
	}

}
