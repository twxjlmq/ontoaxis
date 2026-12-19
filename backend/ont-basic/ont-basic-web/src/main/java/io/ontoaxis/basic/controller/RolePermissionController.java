package io.ontoaxis.basic.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;

import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.basic.vo.ReplaceRolePermissionsVO;
import io.ontoaxis.basic.vo.RolePermissionChangeVO;
import io.ontoaxis.basic.vo.RolePermissionDeltaVO;
import io.ontoaxis.basic.vo.RoleVO;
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
 * 适配角色权限关联的查询、增量授权和整批替换的HTTP请求，响应禁止缓存。
 * <p>
 * 入口拦截执行功能和目标授权，业务服务负责数据与事务。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "rolePermission", description = "适配角色权限关联的查询、增量授权和整批替换的HTTP请求，响应禁止缓存。")
@RestController
@RequestMapping("/api/system/role/{roleId}/permission")
public class RolePermissionController {

	private final AuthorizationMetadataContext authorizationContext;

	private final RolePermissionService rolePermissionService;

	/**
	 * 创建角色权限关联的查询、增量授权和整批替换控制器。
	 * @param rolePermissionService 对应的业务服务
	 * @param authorizationContext 已校验的服务端入口上下文
	 */
	public RolePermissionController(RolePermissionService rolePermissionService,
			AuthorizationMetadataContext authorizationContext) {
		this.authorizationContext = authorizationContext;
		this.rolePermissionService = rolePermissionService;
	}

	/**
	 * 查询目标角色已配置的权限。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 用例执行结果
	 */
	@Operation(operationId = "rolePermissionList", summary = "查询目标角色已配置的权限。")
	@GetMapping("/list")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权")
	public ListResponse<String> list(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId) {
		return ListResponse.success(this.rolePermissionService.findRolePermissions(roleId));
	}

	/**
	 * 执行角色权限替换用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PreAuthorize("@roleManagementAuthorization.covers(#roleId) and @roleManagementAuthorization.grant(#request.permissionCodes)")
	@Operation(operationId = "rolePermissionReplace", summary = "执行角色权限替换用例。")
	@PostMapping("/replace")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleVO> replace(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody ReplaceRolePermissionsVO request) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(roleId));
		RoleDTO role = this.rolePermissionService.replaceRolePermissions(roleId, request.permissionCodes(),
				request.version(), metadata);
		RoleVO response = RoleVO.fromDTO(role);
		return DataResponse.success(response);
	}

	/**
	 * 增量新增角色权限。
	 * @param roleId 角色标识
	 * @param request 新增权限
	 * @return 更新角色
	 */
	@PreAuthorize("@roleManagementAuthorization.grant(#request.permissionCodes)")
	@Operation(operationId = "rolePermissionGrant", summary = "增量新增角色权限。")
	@PostMapping("/grant")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleVO> grant(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody RolePermissionDeltaVO request) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(roleId));
		RoleDTO role = this.rolePermissionService.grantRolePermissions(roleId, request.permissionCodes(), metadata);
		RoleVO response = RoleVO.fromDTO(role);
		return DataResponse.success(response);
	}

	/**
	 * 增量撤销角色权限。
	 * @param roleId 角色标识
	 * @param request 撤销权限
	 * @return 更新角色
	 */
	@PreAuthorize("@roleManagementAuthorization.revoke(#roleId, #request.permissionCodes)")
	@Operation(operationId = "rolePermissionRevoke", summary = "增量撤销角色权限。")
	@PostMapping("/revoke")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleVO> revoke(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody RolePermissionDeltaVO request) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(roleId));
		RoleDTO role = this.rolePermissionService.revokeRolePermissions(roleId, request.permissionCodes(), metadata);
		RoleVO response = RoleVO.fromDTO(role);
		return DataResponse.success(response);
	}

	/**
	 * 原子提交授权差量。
	 * @param roleId 角色标识
	 * @param request 差量集合
	 * @return 更新角色
	 */
	@PreAuthorize("@roleManagementAuthorization.change(#roleId, #request.grantedPermissionCodes, #request.revokedPermissionCodes)")
	@Operation(operationId = "rolePermissionChange", summary = "原子提交授权差量。")
	@PostMapping("/change")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleVO> change(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody RolePermissionChangeVO request) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(roleId));
		RoleDTO role = this.rolePermissionService.changeRolePermissions(roleId, request.grantedPermissionCodes(),
				request.revokedPermissionCodes(), metadata);
		RoleVO response = RoleVO.fromDTO(role);
		return DataResponse.success(response);
	}

}
