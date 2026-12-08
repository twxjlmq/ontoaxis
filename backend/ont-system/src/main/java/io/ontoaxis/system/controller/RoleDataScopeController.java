package io.ontoaxis.system.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;

import io.ontoaxis.platform.dto.CheckedEntryDTO;
import io.ontoaxis.platform.security.context.CheckedEntryContext;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.DataResponse;
import io.ontoaxis.system.capability.RolePermissions;
import io.ontoaxis.system.dto.RoleDataScopeDetailsDTO;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.service.RoleDataScopeService;
import io.ontoaxis.system.vo.RoleDataScopeVO;
import io.ontoaxis.system.vo.SaveRoleDataScopeVO;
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
 * 适配角色数据范围读取与保存HTTP协议，认证授权由入口拦截执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "roleDataScope", description = "适配角色数据范围读取与保存HTTP协议，认证授权由入口拦截执行。")
@RestController
@RequestMapping("/api/system/role/{roleId}/data-scope")
public class RoleDataScopeController {

	private final CheckedEntryContext checkedEntryContext;

	private final RoleDataScopeService roleDataScopeService;

	/**
	 * 创建控制器。
	 * @param roleDataScopeService 数据范围管理用例
	 * @param checkedEntryContext 已校验的服务端入口上下文
	 */
	public RoleDataScopeController(RoleDataScopeService roleDataScopeService, CheckedEntryContext checkedEntryContext) {
		this.checkedEntryContext = checkedEntryContext;
		this.roleDataScopeService = roleDataScopeService;
	}

	/**
	 * 查询角色数据范围。
	 * @param roleId 角色标识
	 * @return 不缓存的范围视图
	 */
	@Operation(operationId = "roleDataScopeGet", summary = "查询角色数据范围。")
	@GetMapping
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleDataScopeVO> get(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId) {
		return DataResponse.success(visible(this.roleDataScopeService.getRoleDataScope(roleId)));
	}

	/**
	 * 保存角色数据范围。
	 * @param roleId 角色标识
	 * @param request 已校验请求
	 * @return 最新视图
	 */
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	@Operation(operationId = "roleDataScopeSave", summary = "保存角色数据范围。")
	@PostMapping("/save")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleDataScopeVO> save(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody SaveRoleDataScopeVO request) {
		return DataResponse.success(visible(this.roleDataScopeService.saveRoleDataScope(roleId, request.mode(),
				request.userIds(), request.departmentIds(), request.version(),
				this.checkedEntryContext.currentFor(roleId).actor().issuer(), metadataFor(roleId))));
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

	/**
	 * 将入口可编辑结论附加到范围视图。
	 * @param view 业务范围数据
	 * @return 带入口可编辑状态的视图
	 */
	private RoleDataScopeVO visible(RoleDataScopeDetailsDTO view) {
		return new RoleDataScopeVO(view.roleId(), view.mode(), view.userIds(), view.departmentIds(), view.users(),
				view.departments(), view.version(), this.checkedEntryContext.currentFor(view.roleId()).scopeEditable());
	}

}
