package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.RoleGroupService;
import io.ontoaxis.basic.vo.BindGroupVO;
import io.ontoaxis.basic.vo.RoleGroupVO;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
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
 * 角色群组管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "roleGroup", description = "角色群组管理")
@RestController
@RequestMapping("/api/system/role/{roleId}/group")
@PreAuthorize("@roleManagementAuthorization.members(#roleId, null)")
public class RoleGroupController {

	private final RoleGroupService roleGroupService;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final AuthorizationMetadataContext authorizationMetadataContext;

	/**
	 * 注入角色群组管理的依赖。
	 * @param roleGroupService 群组关联
	 * @param identityPlatformDirectory 实时目录
	 * @param authorizationMetadataContext 授权元数据
	 */
	public RoleGroupController(RoleGroupService roleGroupService, IdentityPlatformDirectory identityPlatformDirectory,
			AuthorizationMetadataContext authorizationMetadataContext) {
		this.roleGroupService = roleGroupService;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.authorizationMetadataContext = authorizationMetadataContext;
	}

	/**
	 * 查询角色群组列表。
	 * @param roleId 角色标识
	 * @return 绑定的群组
	 */
	@GetMapping("/list")
	@Operation(operationId = "roleGroupList", summary = "读取角色群组")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public ListResponse<RoleGroupVO> list(@Parameter(description = "角色标识") @PathVariable String roleId) {
		return ListResponse.success(this.roleGroupService.findGroups(roleId)
			.stream()
			.map(link -> new RoleGroupVO(link.id(), link.path(), link.audit()))
			.toList());
	}

	/**
	 * 验证群组后进行映射。
	 * @param roleId 角色标识
	 * @param request 群组
	 * @return 绑定结果
	 */
	@PostMapping("/bind")
	@Operation(operationId = "roleGroupBind", summary = "绑定角色群组")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public BaseResponse bind(@Parameter(description = "角色标识") @PathVariable String roleId,
			@Valid @RequestBody BindGroupVO request) {
		this.roleGroupService.bind(roleId, this.identityPlatformDirectory.issuer(),
				this.identityPlatformDirectory.getDepartment(request.groupId()),
				WriteMetadataDTO.fromAuthorization(this.authorizationMetadataContext.requireMatchingTarget(roleId)));
		return BaseResponse.success();
	}

	/**
	 * 解除目标角色上的指定映射。
	 * @param roleId 角色标识
	 * @param id 绑定标识
	 * @return 解绑结果
	 */
	@PostMapping("/{id}/unbind")
	@Operation(operationId = "roleGroupUnbind", summary = "解绑角色群组")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public BaseResponse unbind(@Parameter(description = "角色标识") @PathVariable String roleId,
			@Parameter(description = "绑定标识") @PathVariable String id) {
		this.roleGroupService.unbind(roleId, id,
				WriteMetadataDTO.fromAuthorization(this.authorizationMetadataContext.requireMatchingTarget(roleId)));
		return BaseResponse.success();
	}

}
