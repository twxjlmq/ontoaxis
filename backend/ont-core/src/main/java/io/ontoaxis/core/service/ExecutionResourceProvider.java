package io.ontoaxis.core.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 按执行记录涉及的资源核对当前可见名称，不加载资源定义或构建依赖图。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ExecutionResourceProvider {

	/**
	 * @param actor 本次查询的主体
	 * @param permissions 入口已解析的功能权限
	 * @param kind 执行资源类型
	 * @param ids 本次查询范围内该类型的资源标识
	 * @return 仍可见的标识及名称，不属于本模块的类型返回空映射
	 */
	Map<String, String> visibleExecutionNames(AuthenticatedIdentity actor, Set<String> permissions, String kind,
			List<String> ids);

}
