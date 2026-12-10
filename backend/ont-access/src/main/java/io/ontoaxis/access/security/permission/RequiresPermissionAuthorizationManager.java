package io.ontoaxis.access.security.permission;

import java.lang.reflect.Method;
import java.util.function.Supplier;

import io.ontoaxis.core.dto.CheckedEntryDTO;
import io.ontoaxis.core.security.permission.PermissionEvaluator;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.core.exception.BusinessException;
import org.aopalliance.intercept.MethodInvocation;

import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;

/**
 * 根据入口声明、当前认证主体及可信资源事实作出方法授权决策，不执行目标方法。
 * <p>
 * 拒绝结果交由 Spring Security 原生拦截器执行。通过后仅将可信事实存入本次 Spring 方法调用的私有属性，不修改线程上下文，不管理业务事务或锁。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class RequiresPermissionAuthorizationManager implements AuthorizationManager<MethodInvocation> {

	private final ObjectProvider<PermissionEvaluator> permissionEvaluators;

	private final ObjectProvider<ResourcePermissionChecker> resourcePermissionCheckers;

	private final AuthenticationTrustResolver authenticationTrustResolver = new AuthenticationTrustResolverImpl();

	/**
	 * 延迟获取授权能力，避免基础设施注册时提前创建业务 Bean。
	 * @param permissionEvaluators 功能权限执行能力
	 * @param resourcePermissionCheckers 只读资源与数据范围检查
	 */
	public RequiresPermissionAuthorizationManager(ObjectProvider<PermissionEvaluator> permissionEvaluators,
			ObjectProvider<ResourcePermissionChecker> resourcePermissionCheckers) {
		this.permissionEvaluators = permissionEvaluators;
		this.resourcePermissionCheckers = resourcePermissionCheckers;
	}

	/**
	 * 获取当前认证主体，检查功能权限和适用的数据范围，不返回弃权结果。
	 * @param authentication Spring Security 提供的当前认证主体
	 * @param invocation 本次受保护方法及已绑定参数
	 * @return 明确允许或拒绝的决策
	 * @throws AuthenticationCredentialsNotFoundException 未登录或匿名主体
	 * @throws IllegalStateException 注解或数据来源配置不合法
	 */
	@Override
	public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
			MethodInvocation invocation) {
		if (!this.authenticationTrustResolver.isAuthenticated(authentication.get())) {
			throw new AuthenticationCredentialsNotFoundException("当前请求未认证");
		}
		Class<?> targetClass = AopProxyUtils.ultimateTargetClass(invocation.getThis());
		Method entryMethod = AopUtils.getMostSpecificMethod(invocation.getMethod(), targetClass);
		RequiresPermission permission = AnnotatedElementUtils.findMergedAnnotation(entryMethod,
				RequiresPermission.class);
		if (permission == null) {
			permission = AnnotatedElementUtils.findMergedAnnotation(invocation.getMethod(), RequiresPermission.class);
		}
		if (permission == null || permission.value().length() > 128
				|| !permission.value().matches("[a-z][a-z0-9-]*:[a-z][a-z0-9-]*:[a-z][a-z0-9-]*")) {
			throw new IllegalStateException("权限声明缺失或编码不合法");
		}
		try {
			this.permissionEvaluators.getObject().checkPermission(permission.value());
			CheckedEntryDTO checked = this.resourcePermissionCheckers.getObject()
				.check(permission, entryMethod, invocation.getArguments());
			CheckedEntryInvocationAttributes.setEntry(invocation, checked);
			return new AuthorizationDecision(true);
		}
		catch (BusinessException exception) {
			if (exception.status() == 403) {
				return new AuthorizationDecision(false);
			}
			throw exception;
		}
	}

}
