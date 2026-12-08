package io.ontoaxis.system.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;

import io.ontoaxis.platform.dto.CheckedEntryDTO;
import io.ontoaxis.platform.security.context.CheckedEntryContext;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.DataResponse;
import io.ontoaxis.platform.web.ListResponse;
import io.ontoaxis.system.capability.RolePermissions;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.service.RoleMemberService;
import io.ontoaxis.system.vo.IdentityVO;
import io.ontoaxis.system.vo.RoleMemberVO;
import io.ontoaxis.system.vo.RoleVO;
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

	private final CheckedEntryContext checkedEntryContext;

	private final RoleMemberService roleMemberService;

	/**
	 * 创建角色成员的查询、分配和撤销控制器。
	 * @param roleMemberService 对应的业务服务
	 * @param checkedEntryContext 已校验的服务端入口上下文
	 */
	public RoleMemberController(RoleMemberService roleMemberService, CheckedEntryContext checkedEntryContext) {
		this.checkedEntryContext = checkedEntryContext;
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
			.success(this.roleMemberService.findRoleMembers(roleId).stream().map(IdentityVO::fromModel).toList());
	}

	/**
	 * 将已登记的可信身份分配给角色。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PreAuthorize("@roleManagementAuthorization.members(#roleId, #request.issuer)")
	@Operation(operationId = "roleMemberAssign", summary = "将已登记的可信身份分配给角色。")
	@PostMapping("/assign")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleVO> assign(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody RoleMemberVO request) {
		return DataResponse.success(RoleVO.fromModel(this.roleMemberService.assignRoleMember(roleId, request.issuer(),
				request.subject(), metadataFor(roleId))));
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
		return DataResponse.success(RoleVO.fromModel(this.roleMemberService.revokeRoleMember(roleId, request.issuer(),
				request.subject(), metadataFor(roleId))));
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
