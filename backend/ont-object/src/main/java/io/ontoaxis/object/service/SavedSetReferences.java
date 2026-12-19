package io.ontoaxis.object.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 由引用方检查当前生效的业务定义，不通过展示血缘判定能否删除。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SavedSetReferences {

	/**
	 * @param actor 当前操作人
	 * @param id 集合标识
	 * @return 是否仍有生效的版本依赖此集合
	 */
	boolean usesSavedSet(AuthenticatedIdentity actor, String id);

}
