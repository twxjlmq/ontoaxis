package io.ontoaxis.aip.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 删除助手前检查其他模块是否仍有生效的引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@FunctionalInterface
public interface AgentReferences {

	/**
	 * @param actor 已通过权限检查的工作区主体
	 * @param id 助手标识
	 * @return 是否有生效的应用版本依赖此助手
	 */
	boolean usesAgent(AuthenticatedIdentity actor, String id);

}
