package io.ontoaxis.system.service.impl;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.system.model.RoleModel;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.repository.SubjectRoleRepository;
import io.ontoaxis.system.service.RoleChangeService;
import io.ontoaxis.system.service.RoleService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 组合角色、关联仓储及业务审计服务，统一提供登录准入查询和可信初始化授权。
 * <p>
 * 不复制管理入口的SQL。首次关联及成功审计在完整用例事务中提交，存在外层初始化事务时加入该事务，仅锁定目标角色维护关联约束；
 * 重复关联不重复通知，消费者失败不影响业务提交。管理入口仍须独立验证操作者权限。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleService implements RoleService {

	private final RoleRepository roleRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final RoleChangeService roleChangeService;

	/**
	 * 创建共用角色服务。
	 * @param roleRepository 角色定义
	 * @param subjectRoleRepository 身份角色关联
	 * @param rolePermissionRepository 有效权限查询
	 * @param roleChangeService 引导授权审计
	 */
	public DefaultRoleService(RoleRepository roleRepository, SubjectRoleRepository subjectRoleRepository,
			RolePermissionRepository rolePermissionRepository, RoleChangeService roleChangeService) {
		this.roleRepository = roleRepository;
		this.subjectRoleRepository = subjectRoleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.roleChangeService = roleChangeService;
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
	@Transactional
	public void assignRole(String issuer, String subject, String roleCode) {
		if (issuer == null || issuer.isBlank() || subject == null || subject.isBlank() || roleCode == null
				|| roleCode.isBlank()) {
			throw new IllegalArgumentException("角色关联必须提供稳定身份和角色编码");
		}
		RoleModel role = this.roleRepository.findRoleByCode(roleCode)
			.orElseThrow(() -> new IllegalArgumentException("角色不存在或已停用"));
		role = this.roleRepository.getRoleByIdForUpdate(role.id());
		if (!role.enabled()) {
			throw new IllegalArgumentException("角色不存在或已停用");
		}
		if (this.subjectRoleRepository.insertRoleMember(role.id(), issuer, subject)) {
			this.roleChangeService.publishInitialRoleAssignment(issuer, subject, role,
					this.rolePermissionRepository.findRolePermissionCodes(role.id()));
		}
	}

}
