package io.ontoaxis.access.service.impl;

import java.util.Set;

import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.access.repository.RoleRepository;
import io.ontoaxis.access.repository.SubjectRoleRepository;
import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.access.service.RoleAuditService;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.access.service.support.OidcIdentityProvider;
import io.ontoaxis.access.service.support.RoleDelegationPolicy;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.platform.web.PageRequest;

import org.springframework.transaction.annotation.Transactional;

/**
 * 管理角色定义，协调删除引用检查、委派保护、版本更新及同事务审计。
 * <p>
 * 通过{@link RequiresPermission}与{@link RoleDelegationPolicy}保护写入，委托{@link RoleAuditService}记录结果。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleManagementService implements RoleManagementService {

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final RoleDelegationPolicy roleDelegationPolicy;

	private final OidcIdentityProvider oidcIdentityProvider;

	private final RoleAuditService roleAuditService;

	/**
	 * 装配此服务的明确协作者。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param subjectRoleRepository 身份角色关联
	 * @param roleDelegationPolicy 统一角色权限委派规则
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param roleAuditService 角色白名单审计与提交后日志
	 */
	public DefaultRoleManagementService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, SubjectRoleRepository subjectRoleRepository,
			RoleDelegationPolicy roleDelegationPolicy, OidcIdentityProvider oidcIdentityProvider,
			RoleAuditService roleAuditService) {
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.subjectRoleRepository = subjectRoleRepository;
		this.roleDelegationPolicy = roleDelegationPolicy;
		this.oidcIdentityProvider = oidcIdentityProvider;
		this.roleAuditService = roleAuditService;
	}

	/**
	 * 执行角色分页查询用例。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param pageSize 每页数量，一至一百
	 * @return 匹配角色的分页结果，包含总数与当前页
	 */
	@Override
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION)
	public AccessPage<RoleView> findRoles(String q, int page, int pageSize) {
		validatePagination(q, page, pageSize);
		return this.roleRepository.findRoles(q, page, pageSize);
	}

	/**
	 * 执行角色创建用例。
	 * @param code 新角色的稳定编码
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @return 新建角色的完整快照
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public RoleView createRole(String code, String name, boolean enabled) {
		validateRoleName(name);
		if (code == null || !code.matches("[a-z][a-z0-9_-]{0,63}")) {
			invalidInput("角色编码不合法");
		}
		RoleView created = this.roleRepository.insertRole(code, name, enabled);
		return this.roleAuditService.recordCurrentRoleChange(this.oidcIdentityProvider.getCurrentIdentity(),
				"ROLE_CREATED", created.id(), null, null);
	}

	/**
	 * 执行角色更新用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @param version 客户端读取的预期角色版本
	 * @return 通过版本及内置保护校验的当前角色
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public RoleView updateRole(String roleId, String name, boolean enabled, long version) {
		getEditableRole(roleId, version, true);
		validateRoleName(name);
		// 启用角色同样会委派其已有权限，须复核当前管理者范围。
		this.roleDelegationPolicy
			.checkExistingDelegation(this.rolePermissionRepository.findRolePermissionCodes(roleId));
		this.roleRepository.updateRole(roleId, name, enabled, version);
		return this.roleAuditService.recordCurrentRoleChange(this.oidcIdentityProvider.getCurrentIdentity(),
				"ROLE_UPDATED", roleId, null, null);
	}

	/**
	 * 执行角色删除用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public void deleteRole(String roleId) {
		RoleView role = this.roleRepository.getRoleById(roleId);
		if (role.builtin()) {
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色不能删除");
		}
		this.roleDelegationPolicy
			.checkExistingDelegation(this.rolePermissionRepository.findRolePermissionCodes(roleId));
		this.roleAuditService.recordRoleChange(this.oidcIdentityProvider.getCurrentIdentity(), "ROLE_DELETED", role,
				null, null, this.rolePermissionRepository.findRolePermissionCodes(role.id()));
		if (!this.subjectRoleRepository.findRoleMembers(roleId).isEmpty()) {
			throw new BusinessException(409, "ROLE_HAS_MEMBERS", "请先撤销角色成员");
		}
		this.rolePermissionRepository.replaceRolePermissions(roleId, Set.of());
		this.roleRepository.deleteRole(roleId);

	}

	/**
	 * 限制搜索长度、分页大小及偏移范围。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 */
	private void validatePagination(String q, int page, int size) {
		if (q == null || q.length() > 128 || page < 1 || page > PageRequest.MAX_PAGE || size < 1
				|| size > PageRequest.MAX_PAGE_SIZE) {
			invalidInput("分页或搜索条件不合法");
		}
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
	 * 验证角色展示名称的长度及非空约束。
	 * @param name 角色显示名称，不超过一百二十八字
	 */
	private void validateRoleName(String name) {
		if (name == null || name.isBlank() || name.length() > 128) {
			invalidInput("请输入不超过128字的名称");
		}
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void invalidInput(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

}
