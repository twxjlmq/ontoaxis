package io.ontoaxis.platform.security.permission;

import java.lang.reflect.Method;

import org.aopalliance.intercept.MethodInterceptor;

import org.springframework.aop.Pointcut;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.support.AbstractPointcutAdvisor;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.StaticMethodMatcherPointcut;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;

/**
 * 拦截带权限声明的 Service 方法，在事务 advice 内执行实时鉴权。
 * <p>
 * 事务顺序为 0，本 advisor 顺序为 100。先解析实际实现方法，再回退接口方法； 延迟获取授权 SPI，避免创建基础设施时提前实例化业务
 * Bean。校验失败不调用目标方法。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class PermissionAdvisor extends AbstractPointcutAdvisor {

	private final Pointcut pointcut = new PermissionPointcut();

	private final MethodInterceptor interceptor;

	/**
	 * 创建权限切面，不提供缺省放行实现。
	 * @param permissionEvaluators 唯一业务授权实现的延迟提供者
	 */
	public PermissionAdvisor(ObjectProvider<PermissionEvaluator> permissionEvaluators) {
		setOrder(100);
		this.interceptor = invocation -> {
			Class<?> targetClass = AopProxyUtils.ultimateTargetClass(invocation.getThis());
			RequiresPermission permission = findPermission(invocation.getMethod(), targetClass);
			if (permission == null || permission.value().length() > 128
					|| !permission.value().matches("[a-z][a-z0-9-]*:[a-z][a-z0-9-]*:[a-z][a-z0-9-]*")) {
				throw new IllegalStateException("权限声明缺失或编码不合法");
			}
			permissionEvaluators.getObject().checkPermission(permission.value(), permission.write());
			return invocation.proceed();
		};
	}

	@Override
	public Pointcut getPointcut() {
		return this.pointcut;
	}

	@Override
	public MethodInterceptor getAdvice() {
		return this.interceptor;
	}

	/**
	 * 按实现方法及调用接口方法的顺序查找声明。
	 * @param method 调用方法
	 * @param targetClass 实际目标类型
	 * @return 权限声明，无声明时为空
	 */
	private static RequiresPermission findPermission(Method method, Class<?> targetClass) {
		Method specificMethod = AopUtils.getMostSpecificMethod(method, targetClass);
		RequiresPermission permission = AnnotatedElementUtils.findMergedAnnotation(specificMethod,
				RequiresPermission.class);
		if (permission == null) {
			permission = AnnotatedElementUtils.findMergedAnnotation(method, RequiresPermission.class);
		}
		return permission;
	}

	/**
	 * 仅匹配权限声明，避免代理无关 Bean。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private static final class PermissionPointcut extends StaticMethodMatcherPointcut {

		@Override
		public boolean matches(Method method, Class<?> targetClass) {
			return findPermission(method, targetClass) != null;
		}

	}

}
