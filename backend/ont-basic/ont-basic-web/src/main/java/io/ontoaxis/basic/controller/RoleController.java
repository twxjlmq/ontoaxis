package io.ontoaxis.basic.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;

import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.web.web.PageResponse;
import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.vo.CreateRoleVO;
import io.ontoaxis.basic.vo.RoleVO;
import io.ontoaxis.basic.vo.UpdateRoleVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配角色定义的查询、创建、修改和删除的HTTP请求，响应禁止缓存。
 * <p>
 * 入口拦截执行功能和目标授权，业务服务负责数据与事务。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "role", description = "适配角色定义的查询、创建、修改和删除的HTTP请求，响应禁止缓存。")
@RestController
@RequestMapping("/api/system/role")
public class RoleController {

	private final AuthorizationMetadataContext authorizationContext;

	private final RoleManagementService roleManagementService;

	/**
	 * 创建角色定义的查询、创建、修改和删除控制器。
	 * @param roleManagementService 对应的业务服务
	 * @param authorizationContext 已校验的服务端入口上下文
	 */
	public RoleController(RoleManagementService roleManagementService,
			AuthorizationMetadataContext authorizationContext) {
		this.authorizationContext = authorizationContext;
		this.roleManagementService = roleManagementService;
	}

	/**
	 * 执行角色分页查询用例。
	 * @param q 角色编码或名称搜索词
	 * @param pageRequest 统一分页参数及默认值
	 * @return 用例执行结果
	 */
	@Operation(operationId = "roleList", summary = "执行角色分页查询用例。")
	@GetMapping("/list")
	@RequiresPermission(value = RolePermissions.READ_PERMISSION, label = "查看角色")
	public PageResponse<RoleVO> list(@Parameter(description = "搜索关键词") @RequestParam(defaultValue = "") String q,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<RoleDTO> result = this.roleManagementService.findRoles(q, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(result.items().stream().map(RoleVO::fromDTO).toList(), result.total(), pageRequest);
	}

	/**
	 * 执行角色创建用例。
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@Operation(operationId = "roleCreate", summary = "执行角色创建用例。")
	@PostMapping("/create")
	@RequiresPermission(value = RolePermissions.CREATE_PERMISSION, label = "新增角色")
	public DataResponse<RoleVO> create(@Valid @RequestBody CreateRoleVO request) {
		WriteMetadataDTO metadata = WriteMetadataDTO.fromAuthorization(this.authorizationContext.requireCurrent());
		RoleDTO role = this.roleManagementService.createRole(request.code(), request.name(), request.enabled(),
				metadata);
		RoleVO response = RoleVO.fromDTO(role);
		return DataResponse.success(response);
	}

	/**
	 * 执行角色更新用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PreAuthorize("@roleManagementAuthorization.covers(#roleId)")
	@Operation(operationId = "roleUpdate", summary = "执行角色更新用例。")
	@PostMapping("/{roleId}/update")
	@RequiresPermission(value = RolePermissions.UPDATE_PERMISSION, label = "修改角色",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public DataResponse<RoleVO> update(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId,
			@Valid @RequestBody UpdateRoleVO request) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(roleId));
		RoleDTO role = this.roleManagementService.updateRole(roleId, request.name(), request.enabled(),
				request.version(), metadata);
		RoleVO response = RoleVO.fromDTO(role);
		return DataResponse.success(response);
	}

	/**
	 * 执行角色删除用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 删除成功结果
	 */
	@PreAuthorize("@roleManagementAuthorization.covers(#roleId)")
	@Operation(operationId = "roleDelete", summary = "执行角色删除用例。")
	@PostMapping("/{roleId}/delete")
	@RequiresPermission(value = RolePermissions.DELETE_PERMISSION, label = "删除角色",
			dataProvider = "rolePermissionDataProvider", resourceId = "#roleId")
	public BaseResponse delete(
			@Parameter(description = "目标资源稳定ID", required = true) @PathVariable("roleId") String roleId) {
		WriteMetadataDTO metadata = WriteMetadataDTO
			.fromAuthorization(this.authorizationContext.requireMatchingTarget(roleId));
		this.roleManagementService.deleteRole(roleId, metadata);
		return BaseResponse.success();
	}

}
