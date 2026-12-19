package io.ontoaxis.automation.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 查询运行中的规则对助手的依赖。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AutomationAgentReferences {

	/**
	 * @param actor 负责人
	 * @param id 助手标识
	 * @return 是否仍被启用版本或未完成运行使用
	 */
	boolean usesAgent(AuthenticatedIdentity actor, String id);

}
