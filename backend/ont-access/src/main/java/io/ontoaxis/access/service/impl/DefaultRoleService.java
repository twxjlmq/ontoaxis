package io.ontoaxis.access.service.impl;

import io.ontoaxis.access.repository.AuthorizationWriteLock;
import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.access.repository.RoleRepository;
import io.ontoaxis.access.repository.SubjectRoleRepository;
import io.ontoaxis.access.service.RoleAuditService;
import io.ontoaxis.access.service.RoleService;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 组合角色、关联仓储及业务审计服务，统一提供登录准入查询和可信初始化授权。
 * <p>
 * 不复制管理入口的SQL。首次关联加入调用方事务，先获取统一授权锁； 重复关联不重复写审计，审计失败回滚。管理入口仍须独立验证操作者权限。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleService implements RoleService {

	private final RoleRepository roleRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final RoleAuditService roleAuditService;

	private final AuthorizationWriteLock authorizationWriteLock;

	/**
	 * 创建共用角色服务。
	 * @param roleRepository 角色定义
	 * @param subjectRoleRepository 身份角色关联
	 * @param rolePermissionRepository 有效权限查询
	 * @param roleAuditService 引导授权审计
	 * @param authorizationWriteLock 授权事务锁
	 */
	public DefaultRoleService(RoleRepository roleRepository, SubjectRoleRepository subjectRoleRepository,
			RolePermissionRepository rolePermissionRepository, RoleAuditService roleAuditService,
			AuthorizationWriteLock authorizationWriteLock) {
		this.roleRepository = roleRepository;
		this.subjectRoleRepository = subjectRoleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.roleAuditService = roleAuditService;
		this.authorizationWriteLock = authorizationWriteLock;
	}

	@Override
	public boolean hasAnyRole(String issuer, String subject) {
		return issuer != null && subject != null
				&& !this.subjectRoleRepository.findEffectiveRoleCodes(issuer, subject).isEmpty();
	}

	@Override
	public boolean hasRole(String issuer, String subject, String roleCode) {
		return issuer != null && subject != null && roleCode != null
				&& this.subjectRoleRepository.findEffectiveRoleCodes(issuer, subject).contains(roleCode);
	}

	@Override
	public boolean hasPermission(String issuer, String subject, String permissionCode) {
		return issuer != null && subject != null && permissionCode != null
				&& this.rolePermissionRepository
					.findEffectivePermissionCodes(new AuthenticatedIdentity(issuer, subject, null))
					.contains(permissionCode);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void assignRole(String issuer, String subject, String roleCode) {
		if (issuer == null || issuer.isBlank() || subject == null || subject.isBlank() || roleCode == null
				|| roleCode.isBlank()) {
			throw new IllegalArgumentException("角色关联必须提供稳定身份和角色编码");
		}
		this.authorizationWriteLock.acquireAuthorizationWriteLock();
		RoleView role = this.roleRepository.findRoleByCode(roleCode)
			.orElseThrow(() -> new IllegalArgumentException("角色不存在或已停用"));
		if (!role.enabled()) {
			throw new IllegalArgumentException("角色不存在或已停用");
		}
		if (this.subjectRoleRepository.insertRoleMember(role.id(), issuer, subject)) {
			this.roleAuditService.recordInitialRoleAssignment(issuer, subject, role,
					this.rolePermissionRepository.findRolePermissionCodes(role.id()));
		}
	}

}
