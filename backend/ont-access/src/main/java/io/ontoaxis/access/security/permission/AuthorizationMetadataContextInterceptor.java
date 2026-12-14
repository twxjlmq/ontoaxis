package io.ontoaxis.access.security.permission;

import io.ontoaxis.core.dto.AuthorizationMetadataDTO;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;

/**
 * 仅管理已授权入口事实的作用域，保证异常和嵌套调用后恢复原上下文。
 * <p>
 * 执行顺序在原生方法授权通过之后。只消费本次调用的可信事实，不判断角色、 权限或数据范围，不获取当前用户，不创建事务或锁。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class AuthorizationMetadataContextInterceptor implements MethodInterceptor {

	private final ThreadLocalAuthorizationMetadataContext authorizationContext;

	/**
	 * @param authorizationContext 可信入口事实的作用域
	 */
	public AuthorizationMetadataContextInterceptor(ThreadLocalAuthorizationMetadataContext authorizationContext) {
		this.authorizationContext = authorizationContext;
	}

	@Override
	public Object invoke(MethodInvocation invocation) throws Throwable {
		AuthorizationMetadataDTO checked = AuthorizationInvocationAttributes.takeMetadata(invocation);
		AuthorizationMetadataDTO previous = this.authorizationContext.getAndSet(checked);
		try {
			return invocation.proceed();
		}
		finally {
			this.authorizationContext.restore(previous);
		}
	}

}
