package io.ontoaxis.aip.service;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentFunctionDTO;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 已发布助手的只读函数调用入口。使用当前访问者身份，禁止嵌套和未经明确确认的外发。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AgentFunctionGateway {

	/**
	 * 恢复助手输出前，检查固定版本内部的集合变量和对象、关联查询工具。
	 * @param actor 执行人
	 * @param id 助手标识
	 * @param release 原始发布版本
	 */
	void requireReusableAnswer(AuthenticatedIdentity actor, String id, long release);

	/**
	 * @param actor 当前主体
	 * @param id 助手标识
	 * @param release 正式发布版本
	 * @return 指定版本的启用状态和允许传入的文本变量名称
	 */
	AgentFunctionDTO describe(AuthenticatedIdentity actor, String id, long release);

	/**
	 * 自动化预检和恢复均复核正式定义和当前资源权限，不触发模型。
	 * @param actor 固定负责人
	 * @param id 助手标识
	 * @param release 正式版本
	 * @return 仍可执行的输入签名
	 */
	AgentFunctionDTO validateForAutomation(AuthenticatedIdentity actor, String id, long release);

	/**
	 * @param actor 当前主体
	 * @param id 助手标识
	 * @param input 固定发布版本、消息及明确获准外发的上下文
	 * @return 答复、引用和可见字符串变量
	 */
	AgentAnswerDTO invoke(AuthenticatedIdentity actor, String id, AgentRunDTO input);

}
