package io.ontoaxis.platform.security.context;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

/**
 * 定义认证完成及请求开始的执行上下文初始化钩子，实现归属访问执行模块。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationContextInitializer {

	/**
	 * 重建当前请求授权执行上下文。
	 * @param identity 已验证且已准入身份
	 */
	void initialize(AuthenticatedIdentity identity);

	/** 释放当前请求执行上下文。 */
	void clear();

}
