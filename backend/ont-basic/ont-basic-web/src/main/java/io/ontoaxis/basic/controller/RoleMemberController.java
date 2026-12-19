package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.vo.AssignRoleMembersVO;
import io.ontoaxis.basic.vo.IdentityVO;
import io.ontoaxis.basic.vo.RoleMemberVO;
import io.ontoaxis.basic.vo.RoleVO;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配角色成员的查询、分配和撤销的HTTP请求，响应禁止缓存。
 * <p>
 * 入口拦截执行功能和目标授权，业务服务负责数据与事务。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "roleMember", description = "适配角色成员的查询、分配和撤销的HTTP请求，响应禁止缓存。")
@RestController
@RequestMapping("/api/system/role/{roleId}/member")
public class RoleMemberController {

	private final AuthorizationMetadataContext authorizationMetadataContext;

	private final RoleMemberService roleMemberService;

	/**
	 * 创建角色成员的查询、分配和撤销控制器。
	 * @param roleMemberService 对应的业务服务
	 * @param authorizationMetadataContext 已校验的服务端入口上下文
	 */
	public RoleMemberController(RoleMemberService roleMemberService,
			AuthorizationMetadataContext authorizationMetadataContext) {
		this.authorizationMetadataContext = authorizationMetadataContext;
		this.roleMemberService = roleMemberService;
	}

	/**
	 * 执行成员清单查询用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 用例执行结果
	 */
	@Operation(operationId = "roleMemberList", summary = "执行成员清单查询用例。")
	@GetMapping("/list")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员")
	public ListResponse<IdentityVO> list(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId) {
		return ListResponse
			.success(this.roleMemberService.findRoleMembers(roleId).stream().map(IdentityVO::fromDTO).toList());
	}

	/**
	 * 核验身份平台在用账号并分配角色。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PreAuthorize("@roleManagementAuthorization.members(#roleId, #request.issuer)")
	@Operation(operationId = "roleMemberAssign", summary = "核验所选用户并一次性分配角色，任一用户失败时整批不生效。")
	@PostMapping("/assign")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleVO> assign(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody AssignRoleMembersVO request) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationMetadataContext.requireMatchingTarget(roleId));
		RoleDTO role = this.roleMemberService.assignRoleMembers(roleId, request.issuer(), request.subjects(), metadata);
		RoleVO response = RoleVO.fromDTO(role);
		return DataResponse.success(response);
	}

	/**
	 * 撤销指定角色成员，保护最后一名管理员。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PreAuthorize("@roleManagementAuthorization.members(#roleId, null)")
	@Operation(operationId = "roleMemberRevoke", summary = "撤销指定角色成员，保护最后一名管理员。")
	@PostMapping("/revoke")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleVO> revoke(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody RoleMemberVO request) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationMetadataContext.requireMatchingTarget(roleId));
		RoleDTO role = this.roleMemberService.revokeRoleMember(roleId, request.issuer(), request.subject(), metadata);
		RoleVO response = RoleVO.fromDTO(role);
		return DataResponse.success(response);
	}

}
