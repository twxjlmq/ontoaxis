package io.ontoaxis.wiki.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;

/**
 * 在装配层协调对象、动作及函数的实时可见性检查。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface WikiReferenceResolver {

	/**
	 * @param actor 当前访问者
	 * @param reference 词条声明的资源引用
	 * @return 当前仍有读取权限且资源存在时返回真
	 */
	boolean canRead(AuthenticatedIdentity actor, WikiReferenceDTO reference);

}
