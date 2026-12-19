package io.ontoaxis.automation.service;

import java.util.Map;
import java.util.List;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 调用指定版本的只读助手函数，由应用装配实现。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AutomationAgentGateway {

	/**
	 * 恢复助手输出前，检查固定版本内部的集合变量和对象、关联查询工具。
	 * @param actor 执行人
	 * @param id 助手标识
	 * @param release 原始发布版本
	 */
	void requireReusableAnswer(AuthenticatedIdentity actor, String id, long release);

	/**
	 * @param actor 固定执行人
	 * @param id 助手标识
	 * @param release 正式版本
	 * @param reserve 发布时在事务中锁定引用
	 * @return 已开启只读调用的可见变量
	 */
	List<String> inputs(AuthenticatedIdentity actor, String id, long release, boolean reserve);

	/**
	 * @param actor 固定执行人
	 * @param id 助手标识
	 * @param release 正式版本
	 * @param requestId 已持久化的步骤请求号
	 * @param question 当前消息
	 * @param variables 已确认的输入变量
	 * @return 本轮答复
	 */
	String invoke(AuthenticatedIdentity actor, String id, long release, String requestId, String question,
			Map<String, String> variables);

}
