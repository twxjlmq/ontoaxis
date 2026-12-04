package io.ontoaxis.access.service;

import io.ontoaxis.access.repository.RoleRepository;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 统一执行角色和权限查询，并将角色关联与审计加入调用方事务。
 *
 * <p>
 * {@link RoleRepository} 仅访问 access 前缀表；赋权不是公开接口，管理入口仍需独立校验操作者权限。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class DefaultRoleService implements RoleService {

	private final RoleRepository roleRepository;

	/**
	 * 创建通用角色服务。
	 * @param roleRepository 角色与权限持久边界
	 */
	public DefaultRoleService(RoleRepository roleRepository) {
		this.roleRepository = roleRepository;
	}

	@Override
	public boolean hasAnyRole(String issuer, String subject) {
		return this.roleRepository.hasAnyRole(issuer, subject);
	}

	@Override
	public boolean hasRole(String issuer, String subject, String roleCode) {
		return this.roleRepository.hasRole(issuer, subject, roleCode);
	}

	@Override
	public boolean hasPermission(String issuer, String subject, String permissionCode) {
		return this.roleRepository.hasPermission(issuer, subject, permissionCode);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void assignRole(String issuer, String subject, String roleCode) {
		this.roleRepository.assignRole(issuer, subject, roleCode);
	}

}
