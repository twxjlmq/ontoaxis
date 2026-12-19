package io.ontoaxis.basic.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;

import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.dto.RoleDataScopeDetailsDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.RoleDataScopeService;
import io.ontoaxis.basic.vo.RoleDataScopeVO;
import io.ontoaxis.basic.vo.SaveRoleDataScopeVO;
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

	private final AuthorizationMetadataContext authorizationContext;

	private final RoleDataScopeService roleDataScopeService;

	/**
	 * 创建控制器。
	 * @param roleDataScopeService 数据范围管理用例
	 * @param authorizationContext 已校验的服务端入口上下文
	 */
	public RoleDataScopeController(RoleDataScopeService roleDataScopeService,
			AuthorizationMetadataContext authorizationContext) {
		this.authorizationContext = authorizationContext;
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
	public DataResponse<RoleDataScopeVO> getRoleDataScope(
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
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(roleId));
		RoleDataScopeDetailsDTO saved = this.roleDataScopeService.saveRoleDataScope(roleId, request.mode(),
				request.userIds(), request.departmentIds(), request.version(), metadata.actor().issuer(), metadata);
		RoleDataScopeVO response = visible(saved);
		return DataResponse.success(response);
	}

	/**
	 * 将入口可编辑结论附加到范围视图。
	 * @param view 业务范围数据
	 * @return 带入口可编辑状态的视图
	 */
	private RoleDataScopeVO visible(RoleDataScopeDetailsDTO view) {
		return new RoleDataScopeVO(view.roleId(), view.mode(), view.userIds(), view.departmentIds(), view.users(),
				view.departments(), view.version(),
				this.authorizationContext.requireMatchingTarget(view.roleId()).scopeEditable(), view.audit());
	}

}
