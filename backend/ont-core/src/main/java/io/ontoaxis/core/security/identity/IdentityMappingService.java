package io.ontoaxis.core.security.identity;

/**
 * 在 OIDC 登录或身份目录核验成功后登记展示缓存，不改变应用准入或授权结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityMappingService {

	/**
	 * 缓存可信身份显示信息，不得保存 token、密码或完整 claims。
	 * @param identity 服务端已验证的签发者、稳定主体、登录用户名和姓名或昵称
	 */
	void syncVerifiedIdentity(AuthenticatedIdentity identity);

}
