package io.ontoaxis.mcp.service;

import java.util.Set;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * MCP 个人令牌的来源核验与二次校验，所需权限由工具声明。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface McpPersonalAccess {

	/**
	 * @param actor 申请人身份
	 * @param required 工具声明的全部权限
	 * @return 当前已验证且具有发起权限的个人凭据标识和版本
	 */
	Token current(AuthenticatedIdentity actor, Set<String> required);

	/**
	 * 在业务写事务中检查本人浏览器身份及原始令牌授权。
	 * @param actor 当前确认人
	 * @param token 申请所用个人凭据引用
	 * @param required 工具声明的全部权限
	 */
	void recheck(AuthenticatedIdentity actor, Token token, Set<String> required);

	/** 仅保存最小凭据引用，绝不传递令牌原文。 */
	record Token(String id, long version) {
	}

}
