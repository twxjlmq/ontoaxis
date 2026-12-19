package io.ontoaxis.logic.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;

/**
 * 在保存前校验工作定义。复用正式发布时的编译规则，不调用函数或持久化。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface LogicDraftValidator {

	/**
	 * 校验输入、运算、参数引用与返回类型，集合引用需当前主体可访问。
	 * @param actor 当前主体
	 * @param definition 未发布的函数定义
	 */
	void validate(AuthenticatedIdentity actor, LogicDefinitionDTO definition);

}
