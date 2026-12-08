package io.ontoaxis.platform.security.identity;

/**
 * 查询最小管理员身份事实，不提供业务赋予入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AdministratorIdentityLookup {

	/**
	 * 读取系统管理员角色事实。
	 * @param issuer 签发者
	 * @param subject 主体
	 * @return 是否系统管理员
	 */
	boolean isAdministrator(String issuer, String subject);

}
