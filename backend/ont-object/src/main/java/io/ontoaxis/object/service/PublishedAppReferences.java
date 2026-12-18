package io.ontoaxis.object.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 本体资源删除时查询当前生效的应用引用。实现只能读取引用方自己的数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface PublishedAppReferences {

	/**
	 * @param actor 资源所属主体
	 * @param typeId 对象类型标识
	 * @return 是否仍有生效应用引用此对象类型
	 */
	boolean usesObjectType(AuthenticatedIdentity actor, String typeId);

	/**
	 * @param actor 资源所属主体
	 * @param actionId 动作类型标识
	 * @return 是否仍有生效应用引用此动作的任一版本
	 */
	boolean usesAction(AuthenticatedIdentity actor, String actionId);

}
