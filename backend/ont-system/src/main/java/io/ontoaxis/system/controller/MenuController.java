package io.ontoaxis.system.controller;

import java.util.Arrays;

import jakarta.validation.Valid;

import io.ontoaxis.platform.dto.CheckedEntryDTO;
import io.ontoaxis.platform.enums.MenuType;
import io.ontoaxis.platform.security.context.CheckedEntryContext;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.vo.EnumOptionVO;
import io.ontoaxis.platform.web.BaseResponse;
import io.ontoaxis.platform.web.DataResponse;
import io.ontoaxis.platform.web.ListResponse;
import io.ontoaxis.system.capability.MenuPermissions;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.service.MenuService;
import io.ontoaxis.system.vo.MenuVO;
import io.ontoaxis.system.vo.SaveMenuVO;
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

	private final CheckedEntryContext checkedEntryContext;

	private final MenuService menuService;

	/**
	 * 创建菜单管理接口。
	 * @param menuService 菜单用例
	 * @param checkedEntryContext 已校验的服务端入口上下文
	 */
	public MenuController(MenuService menuService, CheckedEntryContext checkedEntryContext) {
		this.checkedEntryContext = checkedEntryContext;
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
		return ListResponse.success(this.menuService.listMenus().stream().map(MenuVO::fromModel).toList());
	}

	/**
	 * 返回统一菜单类型选项，名称和说明由枚举提供。
	 * @return 不可缓存的枚举候选
	 */
	@Operation(operationId = "menuTypeOptions", summary = "查询菜单类型选项")
	@GetMapping("/type-options")
	@RequiresPermission(value = MenuPermissions.READ_PERMISSION, label = "查看菜单")
	public ListResponse<EnumOptionVO<MenuType>> typeOptions() {
		return ListResponse.success(Arrays.stream(MenuType.values())
			.map(type -> new EnumOptionVO<>(type, type.getLabel(), type.getDescription()))
			.toList());
	}

	/**
	 * 读取菜单配置所需的后端权限候选。
	 * @return 不可缓存的启用权限列表
	 */
	@Operation(operationId = "menuPermissionOptions", summary = "读取菜单配置所需的后端权限候选。")
	@GetMapping("/permission-options")
	@RequiresPermission(value = MenuPermissions.READ_PERMISSION, label = "查看菜单")
	public ListResponse<io.ontoaxis.platform.capability.PermissionDefinition> permissionOptions() {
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
		return DataResponse.success(MenuVO.fromModel(this.menuService.create(command.toDTO(), metadata())));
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
		return DataResponse.success(MenuVO.fromModel(this.menuService.update(id, command.toDTO(), metadataFor(id))));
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
		this.menuService.delete(id, metadataFor(id));
		return BaseResponse.success();
	}

	/**
	 * 获取入口已校验的审计元数据。
	 * @return 服务端写入元数据
	 */
	private WriteMetadataDTO metadata() {
		CheckedEntryDTO entry = this.checkedEntryContext.current();
		return new WriteMetadataDTO(entry.actor(), entry.targetVersion());
	}

	/**
	 * 获取与目标匹配的入口元数据。
	 * @param id 当前请求目标标识
	 * @return 服务端写入元数据
	 */
	private WriteMetadataDTO metadataFor(String id) {
		CheckedEntryDTO entry = this.checkedEntryContext.currentFor(id);
		return new WriteMetadataDTO(entry.actor(), entry.targetVersion());
	}

}
