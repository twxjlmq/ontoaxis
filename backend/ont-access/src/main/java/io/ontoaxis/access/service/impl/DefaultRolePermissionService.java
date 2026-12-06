package io.ontoaxis.access.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.access.repository.RoleRepository;
import io.ontoaxis.access.service.RoleAuditService;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.access.service.support.OidcIdentityProvider;
import io.ontoaxis.access.service.support.PermissionCatalogService;
import io.ontoaxis.access.service.support.RoleDelegationPolicy;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.BusinessException;

import org.springframework.transaction.annotation.Transactional;

/**
 * 执行角色权限查询、增量变更和显式整批替换；真实变化才推进版本和审计。
 * <p>
 * 权限差量与显式替换共享{@link RoleDelegationPolicy}，成功事件由{@link RoleAuditService}记录。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRolePermissionService implements RolePermissionService {

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final PermissionCatalogService permissionCatalogService;

	private final RoleDelegationPolicy roleDelegationPolicy;

	private final OidcIdentityProvider oidcIdentityProvider;

	private final RoleAuditService roleAuditService;

	/**
	 * 装配此服务的明确协作者。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param permissionCatalogService 代码声明权限目录
	 * @param roleDelegationPolicy 统一角色权限委派规则
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param roleAuditService 角色白名单审计与提交后日志
	 */
	public DefaultRolePermissionService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, PermissionCatalogService permissionCatalogService,
			RoleDelegationPolicy roleDelegationPolicy, OidcIdentityProvider oidcIdentityProvider,
			RoleAuditService roleAuditService) {
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.permissionCatalogService = permissionCatalogService;
		this.roleDelegationPolicy = roleDelegationPolicy;
		this.oidcIdentityProvider = oidcIdentityProvider;
		this.roleAuditService = roleAuditService;
	}

	/**
	 * 执行权限目录查询用例。
	 * @return 代码注册的可信权限定义列表
	 */
	@Override
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION)
	public List<PermissionDefinition> findPermissions() {
		return this.permissionCatalogService.findDefinitions();
	}

	/**
	 * 查询目标角色已配置的权限。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 目标角色配置的权限编码列表
	 */
	@Override
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION)
	public List<String> findRolePermissions(String roleId) {
		this.roleRepository.getRoleById(roleId);
		return this.rolePermissionRepository.findRolePermissionCodes(roleId);
	}

	/**
	 * 执行角色权限替换用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param permissionCodes 需要完整替换的权限编码集合
	 * @param version 客户端读取的预期角色版本
	 * @return 通过版本及内置保护校验的当前角色
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public RoleView replaceRolePermissions(String roleId, List<String> permissionCodes, long version) {
		getEditableRole(roleId, version, true);
		if (permissionCodes == null || permissionCodes.size() > 500
				|| permissionCodes.stream().anyMatch(p -> p == null || p.length() > 128)) {
			invalidInput("权限列表不合法");
		}
		Set<String> declared = new HashSet<>(
				this.permissionCatalogService.findDefinitions().stream().map(PermissionDefinition::code).toList());
		if (!declared.containsAll(permissionCodes)) {
			invalidInput("包含未注册的权限");
		}
		this.roleDelegationPolicy.checkDelegation(permissionCodes);
		this.roleDelegationPolicy
			.checkExistingDelegation(this.rolePermissionRepository.findRolePermissionCodes(roleId));
		this.rolePermissionRepository.replaceRolePermissions(roleId, new HashSet<>(permissionCodes));
		this.roleRepository.incrementRoleVersion(roleId, version);
		return this.roleAuditService.recordCurrentRoleChange(this.oidcIdentityProvider.getCurrentIdentity(),
				"ROLE_PERMISSIONS_UPDATED", roleId, null, null);
	}

	/**
	 * 增量新增权限，不重复推进版本或审计。
	 * @param roleId 角色标识
	 * @param permissionCodes 新增编码
	 * @return 当前角色
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public RoleView grantRolePermissions(String roleId, List<String> permissionCodes) {
		return changePermissionsInTransaction(roleId, permissionCodes, List.of());
	}

	/**
	 * 增量撤销权限，不影响其他权限关联。
	 * @param roleId 角色标识
	 * @param permissionCodes 撤销编码
	 * @return 当前角色
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public RoleView revokeRolePermissions(String roleId, List<String> permissionCodes) {
		return changePermissionsInTransaction(roleId, List.of(), permissionCodes);
	}

	/**
	 * 原子应用授权差量，不需要客户端聚合版本。
	 * @param roleId 角色独立标识
	 * @param grantedPermissionCodes 新增编码
	 * @param revokedPermissionCodes 撤销编码
	 * @return 最新角色和版本
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public RoleView changeRolePermissions(String roleId, List<String> grantedPermissionCodes,
			List<String> revokedPermissionCodes) {
		return changePermissionsInTransaction(roleId, grantedPermissionCodes, revokedPermissionCodes);
	}

	/**
	 * 在调用方事务和统一授权锁内校验差量，只写入实际增加和撤销的关联。
	 * @param roleId 角色独立标识
	 * @param granted 新增编码
	 * @param revoked 撤销编码
	 * @return 最新角色及版本，无变化返回原版本
	 */
	private RoleView changePermissionsInTransaction(String roleId, List<String> granted, List<String> revoked) {
		RoleView role = this.roleRepository.getRoleById(roleId);
		if (role.builtin()) {
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色不能修改");
		}
		this.roleDelegationPolicy.validatePermissionCodes(granted);
		this.roleDelegationPolicy.validatePermissionCodes(revoked);
		Set<String> overlap = new HashSet<>(granted);
		overlap.retainAll(revoked);
		if (!overlap.isEmpty()) {
			invalidInput("新增和撤销权限不能重叠");
		}
		Set<String> declared = new HashSet<>(
				this.permissionCatalogService.findDefinitions().stream().map(PermissionDefinition::code).toList());
		if (!declared.containsAll(granted)) {
			invalidInput("包含未注册的权限");
		}
		this.roleDelegationPolicy.checkDelegation(granted);
		this.roleDelegationPolicy.checkExistingDelegation(revoked);
		Set<String> current = new HashSet<>(this.rolePermissionRepository.findRolePermissionCodes(roleId));
		Set<String> changed = new HashSet<>(current);
		changed.addAll(granted);
		changed.removeAll(revoked);
		if (changed.equals(current)) {
			return role;
		}
		Set<String> actualGranted = new HashSet<>(changed);
		actualGranted.removeAll(current);
		Set<String> actualRevoked = new HashSet<>(current);
		actualRevoked.removeAll(changed);
		this.rolePermissionRepository.grantPermissions(roleId, actualGranted);
		this.rolePermissionRepository.revokePermissions(roleId, actualRevoked);
		this.roleRepository.incrementRoleVersion(roleId, role.version());
		String operation = actualRevoked.isEmpty() ? "ROLE_PERMISSIONS_GRANTED"
				: actualGranted.isEmpty() ? "ROLE_PERMISSIONS_REVOKED" : "ROLE_PERMISSIONS_CHANGED";
		return this.roleAuditService.recordCurrentRoleChange(this.oidcIdentityProvider.getCurrentIdentity(), operation,
				roleId, null, null);
	}

	/**
	 * 校验角色当前版本以及内置角色保护。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param version 客户端读取的预期角色版本
	 * @param protect 是否拒绝修改内置角色
	 * @return 操作后的角色快照；幂等无变化时返回原角色
	 */
	private RoleView getEditableRole(String roleId, long version, boolean protect) {
		RoleView role = this.roleRepository.getRoleById(roleId);
		if (role.version() != version) {
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
		}
		if (protect && role.builtin()) {
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色不能修改");
		}
		return role;
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void invalidInput(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

}
