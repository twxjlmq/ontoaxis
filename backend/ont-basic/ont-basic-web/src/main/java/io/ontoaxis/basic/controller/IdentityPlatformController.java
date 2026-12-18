package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.vo.RoleMemberCandidatesVO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.data.domain.Slice;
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

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final IdentityDirectoryService identityDirectoryService;

	/**
	 * 创建身份目录管理能力。
	 * @param identityPlatformDirectory 身份平台公开的只读目录
	 * @param identityDirectoryService 本地身份目录
	 */
	public IdentityPlatformController(IdentityPlatformDirectory identityPlatformDirectory,
			IdentityDirectoryService identityDirectoryService) {
		this.identityDirectoryService = identityDirectoryService;
		this.identityPlatformDirectory = identityPlatformDirectory;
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
		AccessPage<DirectoryUser> result = this.identityPlatformDirectory.findUsers(q, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(result.items(), result.total(), pageRequest);
	}

	/**
	 * 搜索全域用户或分页浏览所选部门及全部下级部门的成员，使用独立的成员管理权限。
	 * @param q 用户搜索词
	 * @param departmentId 可空部门标识
	 * @param pageRequest 统一分页参数
	 * @return 可信签发者和当前页人员
	 */
	@Operation(operationId = "roleMemberCandidates", summary = "搜索身份平台用户或浏览部门及其全部下级成员。")
	@GetMapping("/member/user/list")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员")
	public DataResponse<RoleMemberCandidatesVO> memberUsers(
			@Parameter(description = "全域搜索词，按部门浏览时留空") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "部门标识，含全部下级部门") @RequestParam(required = false) String departmentId,
			@Valid @ModelAttribute PageRequest pageRequest) {
		Slice<DirectoryUser> users = this.identityPlatformDirectory.findMemberCandidates(q, departmentId,
				pageRequest.getPage(), pageRequest.getPageSize());
		return DataResponse.success(new RoleMemberCandidatesVO(this.identityPlatformDirectory.issuer(),
				users.getContent(), users.hasNext()));
	}

	/**
	 * 目录浏览与角色选择复用同一实时分页。
	 * @param q 用户搜索词
	 * @param departmentId 部门标识
	 * @param pageRequest 分页
	 * @return 用户及是否有下一页
	 */
	@GetMapping("/directory/user/list")
	@Operation(operationId = "directoryUsers", summary = "搜索用户或按部门及其下级浏览")
	@RequiresPermission(value = "system:directory:read", label = "查看用户目录")
	public DataResponse<RoleMemberCandidatesVO> directoryUsers(
			@Parameter(description = "全域搜索词") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "部门标识") @RequestParam(required = false) String departmentId,
			@Valid @ModelAttribute PageRequest pageRequest) {
		Slice<DirectoryUser> users = this.identityPlatformDirectory.findMemberCandidates(q, departmentId,
				pageRequest.getPage(), pageRequest.getPageSize());
		return DataResponse.success(new RoleMemberCandidatesVO(this.identityPlatformDirectory.issuer(),
				this.identityDirectoryService.withLocalRecordTimes(users.getContent()), users.hasNext()));
	}

	/**
	 * 按需查询组织树。
	 * @param parentId 上级部门标识
	 * @return 直属部门
	 */
	@GetMapping("/directory/department/list")
	@Operation(operationId = "directoryDepartments", summary = "加载用户目录部门树")
	@RequiresPermission(value = "system:directory:read", label = "查看用户目录")
	public ListResponse<DirectoryDepartment> directoryDepartments(
			@Parameter(description = "父部门标识") @RequestParam(required = false) String parentId) {
		return ListResponse.success(this.identityPlatformDirectory.findDepartments(parentId));
	}

	/**
	 * 为成员选择加载部门，不要求拥有角色授权权限。
	 * @param parentId 可空父部门标识
	 * @return 顶级群组或直接子部门
	 */
	@Operation(operationId = "roleMemberDepartments", summary = "加载角色成员筛选部门。")
	@GetMapping("/member/department/list")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员")
	public ListResponse<DirectoryDepartment> memberDepartments(
			@Parameter(description = "父部门标识") @RequestParam(required = false) String parentId) {
		return ListResponse.success(this.identityPlatformDirectory.findDepartments(parentId));
	}

	/**
	 * 加载顶级群组或父节点直接子部门。
	 * @param parentId 可空父部门ID
	 * @return 部门列表
	 */
	@Operation(operationId = "identityPlatformDepartments", summary = "加载顶级群组或父节点直接子部门。")
	@GetMapping("/department/list")
	@RequiresPermission(value = RolePermissions.MANAGE_PERMISSION, label = "配置角色授权")
	public ListResponse<DirectoryDepartment> departments(
			@Parameter(description = "父部门标识") @RequestParam(required = false) String parentId) {
		return ListResponse.success(this.identityPlatformDirectory.findDepartments(parentId));
	}

}
