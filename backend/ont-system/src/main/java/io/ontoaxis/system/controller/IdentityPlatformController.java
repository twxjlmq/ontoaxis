package io.ontoaxis.system.controller;

import jakarta.validation.Valid;

import io.ontoaxis.platform.security.identity.DirectoryDepartment;
import io.ontoaxis.platform.security.identity.DirectoryUser;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.web.ListResponse;
import io.ontoaxis.platform.web.PageRequest;
import io.ontoaxis.platform.web.PageResponse;
import io.ontoaxis.system.capability.RolePermissions;
import io.ontoaxis.system.service.IdentityPlatformManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配真实身份平台用户分页和部门懒加载，响应禁止缓存。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "identityPlatform", description = "适配真实身份平台用户分页和部门懒加载，响应禁止缓存。")
@RestController
@RequestMapping("/api/system/identity-platform")
public class IdentityPlatformController {

	private final IdentityPlatformManagementService identityPlatformManagementService;

	/**
	 * 创建身份目录管理能力。
	 * @param identityPlatformManagementService 受控候选查询服务
	 */
	public IdentityPlatformController(IdentityPlatformManagementService identityPlatformManagementService) {
		this.identityPlatformManagementService = identityPlatformManagementService;
	}

	/**
	 * 查询用户候选。
	 * @param q 搜索词
	 * @param pageRequest 统一分页参数
	 * @return 用户分页
	 */
	@Operation(operationId = "identityPlatformUsers", summary = "查询用户候选。")
	@GetMapping("/user/list")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权")
	public PageResponse<DirectoryUser> users(
			@Parameter(description = "搜索关键词") @RequestParam(defaultValue = "") String q,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<DirectoryUser> result = this.identityPlatformManagementService.findUsers(q, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(result.items(), result.total(), pageRequest);
	}

	/**
	 * 加载根或父节点直接子部门。
	 * @param parentId 可空父部门ID
	 * @return 部门列表
	 */
	@Operation(operationId = "identityPlatformDepartments", summary = "加载根或父节点直接子部门。")
	@GetMapping("/department/list")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权")
	public ListResponse<DirectoryDepartment> departments(
			@Parameter(description = "父部门标识") @RequestParam(required = false) String parentId) {
		return ListResponse.success(this.identityPlatformManagementService.findDepartments(parentId));
	}

}
