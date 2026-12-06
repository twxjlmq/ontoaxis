package io.ontoaxis.access.service.impl;

import java.util.List;

import io.ontoaxis.access.repository.IdentityMappingRepository;
import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.access.repository.RoleRepository;
import io.ontoaxis.access.repository.SubjectRoleRepository;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.access.service.RoleAuditService;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RoleMemberService;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.access.service.support.OidcIdentityProvider;
import io.ontoaxis.access.service.support.RoleDelegationPolicy;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.BusinessException;

import org.springframework.transaction.annotation.Transactional;

/**
 * 只查询、分配和撤销角色成员；与撤权共享写锁且不推进角色版本。
 * <p>
 * 成员变更复用{@link RequiresPermission}的写锁和{@link RoleDelegationPolicy}，审计参加同一事务。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleMemberService implements RoleMemberService {

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final IdentityMappingRepository identityMappingRepository;

	private final RoleDelegationPolicy roleDelegationPolicy;

	private final OidcIdentityProvider oidcIdentityProvider;

	private final RoleAuditService roleAuditService;

	/**
	 * 装配此服务的明确协作者。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param subjectRoleRepository 身份角色关联
	 * @param identityMappingRepository 已登记身份查询
	 * @param roleDelegationPolicy 统一角色权限委派规则
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param roleAuditService 角色白名单审计与提交后日志
	 */
	public DefaultRoleMemberService(RoleRepository roleRepository, RolePermissionRepository rolePermissionRepository,
			SubjectRoleRepository subjectRoleRepository, IdentityMappingRepository identityMappingRepository,
			RoleDelegationPolicy roleDelegationPolicy, OidcIdentityProvider oidcIdentityProvider,
			RoleAuditService roleAuditService) {
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.subjectRoleRepository = subjectRoleRepository;
		this.identityMappingRepository = identityMappingRepository;
		this.roleDelegationPolicy = roleDelegationPolicy;
		this.oidcIdentityProvider = oidcIdentityProvider;
		this.roleAuditService = roleAuditService;
	}

	/**
	 * 执行成员清单查询用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 目标角色成员的外部身份显示列表
	 */
	@Override
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION)
	public List<IdentityView> findRoleMembers(String roleId) {
		this.roleRepository.getRoleById(roleId);
		return this.subjectRoleRepository.findRoleMembers(roleId);
	}

	/**
	 * 分配角色成员，重复关联不增加审计。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份签发者
	 * @param subject 目标稳定主体
	 * @return 当前角色
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public RoleView assignRoleMember(String roleId, String issuer, String subject) {
		return changeRoleMember(roleId, issuer, subject, true);
	}

	/**
	 * 撤销角色成员，保护最后一名管理员。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份签发者
	 * @param subject 目标稳定主体
	 * @return 当前角色
	 */
	@Override
	@Transactional
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION, write = true)
	public RoleView revokeRoleMember(String roleId, String issuer, String subject) {
		return changeRoleMember(roleId, issuer, subject, false);
	}

	/**
	 * 执行成员分配或撤销用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份在签发者内的稳定标识
	 * @param assign 是否新增成员，否则撤销
	 * @return 操作后的角色快照；幂等无变化时返回原角色
	 */
	private RoleView changeRoleMember(String roleId, String issuer, String subject, boolean assign) {
		RoleView role = this.roleRepository.getRoleById(roleId);
		if (issuer == null || issuer.length() > 512 || subject == null || subject.isBlank() || subject.length() > 255) {
			invalidInput("身份不合法");
		}
		boolean admin = this.subjectRoleRepository.isAdministrator(this.oidcIdentityProvider.getCurrentIdentity());
		if (role.builtin() && !admin) {
			throw new BusinessException(403, "DELEGATION_DENIED", "不能分配或撤销管理员角色");
		}
		this.roleDelegationPolicy
			.checkExistingDelegation(this.rolePermissionRepository.findRolePermissionCodes(roleId));
		if (assign && this.subjectRoleRepository.findRoleMembers(roleId).size() >= 1000
				&& this.subjectRoleRepository.findRoleMembers(roleId)
					.stream()
					.noneMatch(i -> i.issuer().equals(issuer) && i.subject().equals(subject))) {
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员达到首期上限");
		}
		if (assign && (!role.enabled() || !this.oidcIdentityProvider.isTrustedIssuer(issuer)
				|| !this.identityMappingRepository.existsIdentity(issuer, subject))) {
			invalidInput("请选择可信的已登记身份及启用角色");
		}
		if (!assign && role.code().equals("system_admin")) {
			List<IdentityView> members = this.subjectRoleRepository.findRoleMembers(roleId);
			if (members.size() <= 1
					&& members.stream().anyMatch(i -> i.issuer().equals(issuer) && i.subject().equals(subject))) {
				throw new BusinessException(409, "LAST_ADMINISTRATOR", "不能撤销最后一位管理员");
			}
		}
		boolean changed = assign ? this.subjectRoleRepository.insertRoleMember(roleId, issuer, subject)
				: this.subjectRoleRepository.deleteRoleMember(roleId, issuer, subject);
		if (!changed) {
			return role;
		}
		return this.roleAuditService.recordCurrentRoleChange(this.oidcIdentityProvider.getCurrentIdentity(),
				assign ? "ROLE_MEMBER_ASSIGNED" : "ROLE_MEMBER_REVOKED", roleId, issuer, subject);
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void invalidInput(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

}
