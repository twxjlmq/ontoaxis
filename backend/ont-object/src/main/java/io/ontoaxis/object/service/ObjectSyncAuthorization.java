package io.ontoaxis.object.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 在外部读取后重新核对同步执行人的有效授权。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ObjectSyncAuthorization {

	/**
	 * 授权失效时中止本次同步，不发布暂存的实例。
	 * @param actor 授权入口解析的负责人
	 */
	void requireExecution(AuthenticatedIdentity actor);

	/**
	 * 复核关联同步的执行授权。
	 * @param actor 当前关联类型负责人
	 */
	void requireLinkExecution(AuthenticatedIdentity actor);

}
