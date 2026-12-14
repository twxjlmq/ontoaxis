package io.ontoaxis.core.security.identity;

/**
 * 在 OIDC 验证成功后登记最小身份映射，不改变应用准入或授权结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityMappingService {

	/**
	 * 登记可信登录身份，供管理员选择授权；不得保存 token、密码或完整 claims。
	 * @param identity 框架已验证的签发者、稳定主体、登录用户名和姓名/昵称
	 */
	void syncVerifiedIdentity(AuthenticatedIdentity identity);

}
