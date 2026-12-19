package io.ontoaxis.workshop.service;

import java.util.Map;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 应用发布时锁定并检查助手输入，由应用装配提供正式助手版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@FunctionalInterface
public interface AgentReader {

	/**
	 * @param actor 已通过权限检查的工作区主体
	 * @param id 助手标识
	 * @param release 已选择的固定发布号
	 * @return 允许绑定的变量名及对象类型标识。空标识表示可输入文本，非空表示可输出对象集合
	 */
	Map<String, String> inputs(AuthenticatedIdentity actor, String id, long release);

}
