package io.ontoaxis.basic.service.impl;

import io.ontoaxis.basic.service.AdministratorService;
import io.ontoaxis.basic.service.RoleService;

import org.springframework.stereotype.Service;

/**
 * 查询本枢管理员身份，并将首次授权和审计加入初始化事务。
 *
 * <p>
 * 此类型仅委派给{@link RoleService}的完整角色关联用例，不声明自己的事务边界。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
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
	public void grantInitialAdministrator(String issuer, String subject) {
		this.roleService.assignRole(issuer, subject, SYSTEM_ADMIN_ROLE);
	}

}
