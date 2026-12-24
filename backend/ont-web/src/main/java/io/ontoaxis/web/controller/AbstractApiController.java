package io.ontoaxis.web.controller;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.util.SpringBeanUtils;

/**
 * 控制器公共基类，统一提供可信当前身份访问能力。
 *
 * <p>
 * 子类通过继承复用当前登录身份的解析，不直接依赖身份提供器；基类不声明控制器映射，也不承担业务规则或权限判定。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class AbstractApiController {

	/**
	 * 获取当前请求已认证的可信身份。
	 * @return 当前操作人身份
	 */
	protected final AuthenticatedIdentity currentIdentity() {
		return SpringBeanUtils.getBean(CurrentIdentityProvider.class).getCurrentIdentity();
	}

	/**
	 * 判断签发者是否属于可信配置。
	 * @param issuer 身份签发者
	 * @return 是否可信
	 */
	protected final boolean isTrustedIssuer(String issuer) {
		return SpringBeanUtils.getBean(CurrentIdentityProvider.class).isTrustedIssuer(issuer);
	}

}
