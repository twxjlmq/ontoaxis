package io.ontoaxis.platform.security.identity;

/**
 * 提供已经验证的当前主体及可信签发者检查。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface CurrentIdentityProvider {

	/**
	 * 解析可信当前主体。
	 * @return 已验证当前身份
	 */
	AuthenticatedIdentity getCurrentIdentity();

	/**
	 * 核验签发者是否属于可信配置。
	 * @param issuer 签发者
	 * @return 是否可信
	 */
	boolean isTrustedIssuer(String issuer);

}
