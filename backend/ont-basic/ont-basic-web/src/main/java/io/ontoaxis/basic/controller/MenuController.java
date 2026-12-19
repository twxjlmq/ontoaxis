package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.core.enums.EnumUtils;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.core.vo.ValueLabelDescriptionVO;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
import io.ontoaxis.basic.capability.MenuPermissions;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.MenuService;
import io.ontoaxis.basic.vo.MenuVO;
import io.ontoaxis.basic.vo.SaveMenuVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 只适配菜单定义管理，入口拦截负责授权，业务事务由{@link MenuService}负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "menu", description = "只适配菜单定义管理，入口拦截负责授权，业务事务由{@link MenuService}负责。")
@RestController
@RequestMapping("/api/system/menu")
public class MenuController {

	private final AuthorizationMetadataContext authorizationContext;

	private final MenuService menuService;

	/**
	 * 创建菜单管理接口。
	 * @param menuService 菜单用例
	 * @param authorizationContext 已校验的服务端入口上下文
	 */
	public MenuController(MenuService menuService, AuthorizationMetadataContext authorizationContext) {
		this.authorizationContext = authorizationContext;
		this.menuService = menuService;
	}

	/**
	 * 查询菜单列表。
	 * @return 不可缓存的菜单集合响应
	 */
	@Operation(operationId = "menuList", summary = "查询菜单列表。")
	@GetMapping("/list")
	@RequiresPermission(value = MenuPermissions.READ_PERMISSION, label = "查看菜单")
	public ListResponse<MenuVO> list() {
		return ListResponse.success(this.menuService.listMenus().stream().map(MenuVO::fromDTO).toList());
	}

	/**
	 * 返回统一菜单类型选项，名称和说明由枚举提供。
	 * @return 不可缓存的枚举候选
	 */
	@Operation(operationId = "menuTypeOptions", summary = "查询菜单类型选项")
	@GetMapping("/type-options")
	@RequiresPermission(value = MenuPermissions.READ_PERMISSION, label = "查看菜单")
	public ListResponse<ValueLabelDescriptionVO<String>> typeOptions() {
		return ListResponse.success(EnumUtils.toValueLabelDescriptionList(MenuType.class));
	}

	/**
	 * 读取菜单配置所需的后端权限候选。
	 * @return 不可缓存的启用权限列表
	 */
	@Operation(operationId = "menuPermissionOptions", summary = "读取菜单配置所需的后端权限候选。")
	@GetMapping("/permission-options")
	@RequiresPermission(value = MenuPermissions.READ_PERMISSION, label = "查看菜单")
	public ListResponse<io.ontoaxis.core.capability.PermissionDefinition> permissionOptions() {
		return ListResponse.success(this.menuService.findPermissionOptions());
	}

	/**
	 * 创建菜单。
	 * @param command 菜单命令
	 * @return 新建菜单响应
	 */
	@Operation(operationId = "menuCreate", summary = "创建菜单。")
	@PostMapping("/create")
	@RequiresPermission(value = MenuPermissions.CREATE_PERMISSION, label = "新增菜单")
	public DataResponse<MenuVO> create(@Valid @RequestBody SaveMenuVO command) {
		WriteMetadataDTO metadata = WriteMetadataDTO.fromAuthorization(this.authorizationContext.requireCurrent());
		MenuDTO menu = this.menuService.create(command.toDTO(), metadata);
		MenuVO response = MenuVO.fromDTO(menu);
		return DataResponse.success(response);
	}

	/**
	 * 修改菜单。
	 * @param id 菜单标识
	 * @param command 更新命令
	 * @return 更新后的菜单响应
	 */
	@Operation(operationId = "menuUpdate", summary = "修改菜单。")
	@PostMapping("/{id}/update")
	@RequiresPermission(value = MenuPermissions.UPDATE_PERMISSION, label = "修改菜单", resourceId = "#id")
	public DataResponse<MenuVO> update(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("id") String id,
			@Valid @RequestBody SaveMenuVO command) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(id));
		MenuDTO menu = this.menuService.update(id, command.toDTO(), metadata);
		MenuVO response = MenuVO.fromDTO(menu);
		return DataResponse.success(response);
	}

	/**
	 * 删除菜单。
	 * @param id 菜单标识
	 * @return 仅含code/msg的成功响应
	 */
	@Operation(operationId = "menuDelete", summary = "删除菜单。")
	@PostMapping("/{id}/delete")
	@RequiresPermission(value = MenuPermissions.DELETE_PERMISSION, label = "删除菜单", resourceId = "#id")
	public BaseResponse delete(@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("id") String id) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(id));
		this.menuService.delete(id, metadata);
		return BaseResponse.success();
	}

}
