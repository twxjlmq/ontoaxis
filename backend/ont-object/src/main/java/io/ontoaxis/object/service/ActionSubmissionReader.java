package io.ontoaxis.object.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 按调用者已核验的动作和实例查看范围，只读检查当前动作模型与对象状态条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ActionSubmissionReader {

	/**
	 * @param actor 当前查看人
	 * @param actionId 动作标识
	 * @param version 当前检查的定义版本
	 * @param objectId 已选对象，空值仅校验定义
	 * @throws io.ontoaxis.core.exception.BusinessException 模型失效、实例不可见或条件不满足
	 */
	void check(AuthenticatedIdentity actor, String actionId, long version, String objectId);

}
