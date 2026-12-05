package io.ontoaxis.access.controller;

import java.util.List;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.access.service.IdentityDirectoryService;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RoleMemberService;
import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.platform.capability.PermissionDefinition;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 将角色管理 HTTP 请求适配到显式授权用例，所有结果禁止缓存。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
public class AccessManagementController {

	private final RoleManagementService roleManagementService;

	private final RolePermissionService rolePermissionService;

	private final RoleMemberService roleMemberService;

	private final IdentityDirectoryService identityDirectoryService;

	private final AuthorizationService authorizationService;

	/**
	 * 创建按业务职责直接调用服务的HTTP适配器。
	 * @param roleManagementService RoleManagementService对应能力
	 * @param rolePermissionService RolePermissionService对应能力
	 * @param roleMemberService RoleMemberService对应能力
	 * @param identityDirectoryService IdentityDirectoryService对应能力
	 * @param authorizationService AuthorizationService对应能力
	 */
	public AccessManagementController(RoleManagementService roleManagementService,
			RolePermissionService rolePermissionService, RoleMemberService roleMemberService,
			IdentityDirectoryService identityDirectoryService, AuthorizationService authorizationService) {
		this.roleManagementService = roleManagementService;
		this.rolePermissionService = rolePermissionService;
		this.roleMemberService = roleMemberService;
		this.identityDirectoryService = identityDirectoryService;
		this.authorizationService = authorizationService;
	}

	/**
	 * 为成功结果设置禁止缓存的响应头。
	 * @param body 成功响应内容
	 * @return 用例执行结果
	 */
	private <T> ResponseEntity<T> response(T body) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
	}

	/**
	 * 执行角色分页查询用例。
	 * @param q 角色编码或名称搜索词
	 * @param page 从一开始的页码
	 * @param pageSize 每页条数
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/roles")
	public ResponseEntity<AccessPage<RoleView>> roles(@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize) {
		return response(this.roleManagementService.findRoles(q, page, pageSize));
	}

	/**
	 * 执行权限目录查询用例。
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/permissions")
	public ResponseEntity<List<PermissionDefinition>> permissions() {
		return response(this.rolePermissionService.findPermissions());
	}

	/**
	 * 执行capabilities用例。
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/capabilities")
	public ResponseEntity<Set<String>> capabilities() {
		return response(this.authorizationService.currentPermissions());
	}

	/**
	 * 执行角色创建用例。
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/create")
	public ResponseEntity<RoleView> create(@Valid @RequestBody CreateRole request) {
		return response(this.roleManagementService.createRole(request.code(), request.name(), request.enabled()));
	}

	/**
	 * 执行角色更新用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{roleId}/update")
	public ResponseEntity<RoleView> update(@PathVariable String roleId, @Valid @RequestBody UpdateRole request) {
		return response(
				this.roleManagementService.updateRole(roleId, request.name(), request.enabled(), request.version()));
	}

	/**
	 * 执行角色删除用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 删除成功结果
	 */
	@PostMapping("/api/access/roles/{roleId}/delete")
	public ResponseEntity<Success> delete(@PathVariable String roleId) {
		this.roleManagementService.deleteRole(roleId);
		return response(new Success(true));
	}

	/**
	 * 查询目标角色已配置的权限。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/roles/{roleId}/permissions")
	public ResponseEntity<List<String>> rolePermissions(@PathVariable String roleId) {
		return response(this.rolePermissionService.findRolePermissions(roleId));
	}

	/**
	 * 执行角色权限替换用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{roleId}/permissions/replace")
	public ResponseEntity<RoleView> replaceRolePermissions(@PathVariable String roleId,
			@Valid @RequestBody Permissions request) {
		return response(this.rolePermissionService.replaceRolePermissions(roleId, request.permissionCodes(),
				request.version()));
	}

	/**
	 * 执行身份目录查询用例。
	 * @param q 主体标识或用户名搜索词
	 * @param page 从一开始的页码
	 * @param pageSize 每页条数
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/identities")
	public ResponseEntity<AccessPage<IdentityView>> identities(@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize) {
		return response(this.identityDirectoryService.findIdentities(q, page, pageSize));
	}

	/**
	 * 执行成员清单查询用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/roles/{roleId}/members")
	public ResponseEntity<List<IdentityView>> members(@PathVariable String roleId) {
		return response(this.roleMemberService.findRoleMembers(roleId));
	}

	/**
	 * 将已登记的可信身份分配给角色。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{roleId}/members/assign")
	public ResponseEntity<RoleView> assign(@PathVariable String roleId, @Valid @RequestBody Member request) {
		return response(this.roleMemberService.assignRoleMember(roleId, request.issuer(), request.subject()));
	}

	/**
	 * 撤销指定角色成员，保护最后一名管理员。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{roleId}/members/revoke")
	public ResponseEntity<RoleView> revoke(@PathVariable String roleId, @Valid @RequestBody Member request) {
		return response(this.roleMemberService.revokeRoleMember(roleId, request.issuer(), request.subject()));
	}

	/**
	 * 创建角色请求。
	 *
	 * @param code 新角色的稳定编码
	 * @param name 角色显示名称
	 * @param enabled 初始启用状态
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record CreateRole(String code, String name, @NotNull Boolean enabled) {
	}

	/**
	 * 修改角色请求。
	 *
	 * @param name 修改后的角色显示名称
	 * @param enabled 目标启用状态
	 * @param version 客户端读取的角色版本
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record UpdateRole(String name, @NotNull Boolean enabled, @NotNull @PositiveOrZero Long version) {
	}

	/**
	 * 角色权限修改请求。
	 *
	 * @param permissionCodes 完整替换的已注册权限集合
	 * @param version 客户端读取的角色版本
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Permissions(List<String> permissionCodes, @NotNull @PositiveOrZero Long version) {
	}

	/**
	 * 成员角色修改请求。
	 *
	 * @param issuer 已登记身份的可信签发者
	 * @param subject 所选身份的稳定主体标识
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Member(String issuer, String subject) {
	}

	/**
	 * 操作成功结果。
	 *
	 * @param success 命令已成功提交时为true
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Success(boolean success) {
	}

	/**
	 * 增量新增角色权限。
	 * @param roleId 角色标识
	 * @param request 新增权限
	 * @return 更新角色
	 */
	@PostMapping("/api/access/roles/{roleId}/permissions/grant")
	public ResponseEntity<RoleView> grantRolePermissions(@PathVariable String roleId,
			@Valid @RequestBody PermissionDelta request) {
		return response(this.rolePermissionService.grantRolePermissions(roleId, request.permissionCodes()));
	}

	/**
	 * 增量撤销角色权限。
	 * @param roleId 角色标识
	 * @param request 撤销权限
	 * @return 更新角色
	 */
	@PostMapping("/api/access/roles/{roleId}/permissions/revoke")
	public ResponseEntity<RoleView> revokeRolePermissions(@PathVariable String roleId,
			@Valid @RequestBody PermissionDelta request) {
		return response(this.rolePermissionService.revokeRolePermissions(roleId, request.permissionCodes()));
	}

	/**
	 * 原子提交授权差量。
	 * @param roleId 角色标识
	 * @param request 差量集合
	 * @return 更新角色
	 */
	@PostMapping("/api/access/roles/{roleId}/permissions/change")
	public ResponseEntity<RoleView> changeRolePermissions(@PathVariable String roleId,
			@Valid @RequestBody PermissionChange request) {
		return response(this.rolePermissionService.changeRolePermissions(roleId, request.grantedPermissionCodes(),
				request.revokedPermissionCodes()));
	}

	/**
	 * 权限增量请求。
	 *
	 * @param permissionCodes 待新增或撤销的权限编码
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record PermissionDelta(@NotNull List<String> permissionCodes) {
	}

	/**
	 * 页面授权差量请求。
	 *
	 * @param grantedPermissionCodes 本次新增的权限编码
	 * @param revokedPermissionCodes 本次撤销的权限编码
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record PermissionChange(@NotNull List<String> grantedPermissionCodes,
			@NotNull List<String> revokedPermissionCodes) {
	}

}
