package io.ontoaxis.system.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;

import io.ontoaxis.platform.dto.CheckedEntryDTO;
import io.ontoaxis.platform.security.context.CheckedEntryContext;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.web.BaseResponse;
import io.ontoaxis.platform.web.DataResponse;
import io.ontoaxis.platform.web.PageRequest;
import io.ontoaxis.platform.web.PageResponse;
import io.ontoaxis.system.capability.RolePermissions;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.RoleModel;
import io.ontoaxis.system.service.RoleManagementService;
import io.ontoaxis.system.vo.CreateRoleVO;
import io.ontoaxis.system.vo.RoleVO;
import io.ontoaxis.system.vo.UpdateRoleVO;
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

	private final CheckedEntryContext checkedEntryContext;

	private final RoleManagementService roleManagementService;

	/**
	 * 创建角色定义的查询、创建、修改和删除控制器。
	 * @param roleManagementService 对应的业务服务
	 * @param checkedEntryContext 已校验的服务端入口上下文
	 */
	public RoleController(RoleManagementService roleManagementService, CheckedEntryContext checkedEntryContext) {
		this.checkedEntryContext = checkedEntryContext;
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
		AccessPage<RoleModel> result = this.roleManagementService.findRoles(q, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(result.items().stream().map(RoleVO::fromModel).toList(), result.total(),
				pageRequest);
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
		return DataResponse.success(RoleVO.fromModel(
				this.roleManagementService.createRole(request.code(), request.name(), request.enabled(), metadata())));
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
		return DataResponse.success(RoleVO.fromModel(this.roleManagementService.updateRole(roleId, request.name(),
				request.enabled(), request.version(), metadataFor(roleId))));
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
		this.roleManagementService.deleteRole(roleId, metadataFor(roleId));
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
