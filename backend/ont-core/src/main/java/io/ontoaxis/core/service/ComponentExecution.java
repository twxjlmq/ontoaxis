package io.ontoaxis.core.service;

import java.util.function.Supplier;

import io.ontoaxis.core.dto.ComponentOriginDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 在组件宿主核实绑定后关联执行，宿主权限不能替代目标资源权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ComponentExecution {

	/**
	 * @param actor 当前请求身份
	 * @param origin 组件位置，独立调用时为空
	 * @param kind 目标类型，由资源入口指定
	 * @param resourceId 实际调用的资源
	 * @param version 实际调用的版本
	 * @param work 沿用资源自身授权和事务的执行入口
	 * @param <T> 目标执行结果类型
	 * @return 原始执行结果
	 */
	<T> T call(AuthenticatedIdentity actor, ComponentOriginDTO origin, String kind, String resourceId, long version,
			Supplier<T> work);

}
