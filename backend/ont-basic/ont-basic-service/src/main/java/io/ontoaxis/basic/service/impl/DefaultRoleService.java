package io.ontoaxis.basic.service.impl;

import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.RoleGrantDTO;
import io.ontoaxis.basic.entity.SysIdentity;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.repository.impl.IdentityAccessStore;
import io.ontoaxis.basic.service.RoleService;

import org.springframework.stereotype.Service;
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
@Service
public class DefaultRoleService implements RoleService {

	private final RoleRepositoryOperations roleRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final RoleGrantService roleGrantService;

	private final IdentityAccessStore identityAccessStore;

	/**
	 * 创建共用角色服务。
	 * @param roleRepository 角色定义
	 * @param subjectRoleRepository 身份角色关联
	 * @param rolePermissionRepository 有效权限查询
	 * @param roleGrantService 实时角色来源
	 * @param identityAccessStore 本地访问状态
	 */
	public DefaultRoleService(RoleRepositoryOperations roleRepository, SubjectRoleRepository subjectRoleRepository,
			RolePermissionRepository rolePermissionRepository, RoleGrantService roleGrantService,
			IdentityAccessStore identityAccessStore) {
		this.roleGrantService = roleGrantService;
		this.identityAccessStore = identityAccessStore;
		this.roleRepository = roleRepository;
		this.subjectRoleRepository = subjectRoleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
	}

	@Override
	public boolean isSuspended(String issuer, String subject) {
		return this.identityAccessStore.findIdentity(issuer, subject).map(SysIdentity::isSuspended).orElse(false);
	}

	@Override
	public boolean hasAnyRole(String issuer, String subject) {
		return issuer != null && subject != null
				&& (!this.subjectRoleRepository.findGrants(issuer, subject, Set.of()).isEmpty()
						|| !this.roleGrantService.findGrants(issuer, subject).isEmpty());
	}

	@Override
	public boolean hasRole(String issuer, String subject, String roleCode) {
		return issuer != null && subject != null && roleCode != null
				&& ("system_admin".equals(roleCode) ? this.subjectRoleRepository.findGrants(issuer, subject, Set.of())
						: this.roleGrantService.findGrants(issuer, subject))
					.stream()
					.anyMatch(grant -> grant.code().equals(roleCode));
	}

	@Override
	public boolean hasPermission(String issuer, String subject, String permissionCode) {
		return issuer != null && subject != null && permissionCode != null
				&& this.rolePermissionRepository
					.findEffectivePermissionCodes(this.roleGrantService.findGrants(issuer, subject)
						.stream()
						.map(RoleGrantDTO::roleId)
						.collect(Collectors.toSet()))
					.contains(permissionCode);
	}

	@Override
	@Transactional
	public void assignRole(String issuer, String subject, String roleCode) {
		if (issuer == null || issuer.isBlank() || subject == null || subject.isBlank() || roleCode == null
				|| roleCode.isBlank()) {
			throw new IllegalArgumentException("角色关联必须提供稳定身份和角色编码");
		}
		RoleDTO role = this.roleRepository.findRoleByCode(roleCode)
			.orElseThrow(() -> new IllegalArgumentException("角色不存在或已停用"));
		role = this.roleRepository.getRoleByIdForUpdate(role.id());
		if (!role.enabled()) {
			throw new IllegalArgumentException("角色不存在或已停用");
		}
		this.subjectRoleRepository.insertInitialRoleMember(role.id(), issuer, subject);
	}

}
