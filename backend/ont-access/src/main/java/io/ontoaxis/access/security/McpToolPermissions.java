package io.ontoaxis.access.security;

import java.util.Set;

/**
 * 凭据管理所需的工具授权目录。未登记或未启用机器委派的工具不可授予应用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface McpToolPermissions {

	/**
	 * @return 指定委派范围是否有工具支持，且已满足该工具的所有权限要求
	 */
	boolean supports(String scope, Set<String> scopes);

	/**
	 * @return 资源标识是否符合已登记的机器授权格式
	 */
	boolean validResource(String key);

	/**
	 * @return 在给定范围内可授予机器的工具
	 */
	Set<String> available(Set<String> scopes);

}
