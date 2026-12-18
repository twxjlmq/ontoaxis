package io.ontoaxis.object.service;

import java.util.Set;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 同一业务库内发布应用时，在发布事务中预留引用目标，防止写入和目标删除交错。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface PublicationTargets {

	/**
	 * 在调用方提交或回滚前，保证引用的动作和对象类型仍可用。不会创建新的发布或业务数据。
	 * @param actor 发布主体
	 * @param actions 动作类型标识
	 * @param types 对象类型标识
	 */
	void reserve(AuthenticatedIdentity actor, Set<String> actions, Set<String> types);

}
