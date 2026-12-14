package io.ontoaxis.access.security.permission;

import io.ontoaxis.core.dto.AuthorizationMetadataDTO;
import org.aopalliance.intercept.MethodInvocation;

import org.springframework.aop.ProxyMethodInvocation;

/**
 * 在同一次 Spring 方法调用中传递授权后事实，不使用线程缓存或客户端参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AuthorizationInvocationAttributes {

	private static final String ATTRIBUTE = AuthorizationInvocationAttributes.class.getName() + ".entry";

	private AuthorizationInvocationAttributes() {
	}

	/**
	 * 仅供授权管理器在全部检查成功后存入本次调用结果。
	 * @param invocation 当前 Spring 调用
	 * @param entry 可信操作者与目标事实
	 */
	static void setMetadata(MethodInvocation invocation, AuthorizationMetadataDTO entry) {
		requireProxyInvocation(invocation).setUserAttribute(ATTRIBUTE, entry);
	}

	/**
	 * 一次性取出结果，缺失即停止调用，不能自行构造缺省授权。
	 * @param invocation 当前 Spring 调用
	 * @return 已通过授权检查的入口事实
	 */
	static AuthorizationMetadataDTO takeMetadata(MethodInvocation invocation) {
		ProxyMethodInvocation proxy = requireProxyInvocation(invocation);
		Object entry = proxy.getUserAttribute(ATTRIBUTE);
		proxy.setUserAttribute(ATTRIBUTE, null);
		if (!(entry instanceof AuthorizationMetadataDTO checked)) {
			throw new IllegalStateException("缺少原生方法授权结果");
		}
		return checked;
	}

	/**
	 * 仅支持当前项目的 Spring 代理方式，不在不支持的调用环境中降级放行。
	 * @param invocation 方法调用
	 * @return Spring 调用私有属性载体
	 */
	private static ProxyMethodInvocation requireProxyInvocation(MethodInvocation invocation) {
		if (!(invocation instanceof ProxyMethodInvocation proxy)) {
			throw new IllegalStateException("入口上下文需要 Spring 方法代理调用");
		}
		return proxy;
	}

}
