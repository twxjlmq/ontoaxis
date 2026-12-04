package io.ontoaxis.platform.security.identity;

/**
 * 定义认证成功后、准入判断前可执行的一次性初始化扩展。
 *
 * <p>
 * system 模块负责初始化事务与完成状态；此契约不授予上游身份角色任何本地权限。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public interface IdentityInitializationService {

	/**
	 * 对可信身份执行显式配置的一次性初始化，不符合条件时保持未授权。
	 * @param identity 已验证的身份，不允许使用前端提交的用户名
	 */
	void initializeIfEligible(AuthenticatedIdentity identity);

}
