package io.ontoaxis.system.service;

import io.ontoaxis.system.service.impl.DefaultAdministratorService;

/**
 * 提供本枢管理员身份授权，不管理 Keycloak 用户或身份组。
 *
 * <p>
 * {@link DefaultAdministratorService} 将管理员语义委托给通用角色模型；此门面不拥有事务，完整角色关联用例由系统初始化流程调用。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AdministratorService extends io.ontoaxis.platform.security.identity.AdministratorIdentityLookup {

	/**
	 * 查询当前稳定身份是否具有本枢管理员授权。
	 * @param issuer 可信身份签发者
	 * @param subject 稳定主体标识
	 * @return 授权存在时为 true，缺少数据库上下文时不授予管理员
	 */
	boolean isAdministrator(String issuer, String subject);

	/**
	 * 委派完整角色关联用例创建首次管理员授权及安全审计。
	 * @param issuer 可信身份签发者
	 * @param subject 稳定主体标识
	 */
	void grantInitialAdministrator(String issuer, String subject);

}
