package io.ontoaxis.access.service.impl;

import io.ontoaxis.access.service.AdministratorService;
import io.ontoaxis.access.service.RoleService;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 查询本枢管理员身份，并将首次授权和审计加入初始化事务。
 *
 * <p>
 * {@link RoleService} 负责通用角色模型；MANDATORY 防止授权脱离初始化状态事务独立提交。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultAdministratorService implements AdministratorService {

	private static final String SYSTEM_ADMIN_ROLE = "system_admin";

	private final RoleService roleService;

	/**
	 * 创建管理员授权服务。
	 * @param roleService 通用角色关联服务
	 */
	public DefaultAdministratorService(RoleService roleService) {
		this.roleService = roleService;
	}

	@Override
	public boolean isAdministrator(String issuer, String subject) {
		return this.roleService.hasRole(issuer, subject, SYSTEM_ADMIN_ROLE);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void grantInitialAdministrator(String issuer, String subject) {
		this.roleService.assignRole(issuer, subject, SYSTEM_ADMIN_ROLE);
	}

}
