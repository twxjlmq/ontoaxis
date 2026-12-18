package io.ontoaxis.access.security.permission;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Supplier;

import io.ontoaxis.access.security.ExternalAuthentication;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.core.dto.AuthorizationMetadataDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.permission.PermissionEvaluator;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import org.aopalliance.intercept.MethodInvocation;

import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * 根据入口声明、当前认证主体及可信资源事实作出方法授权决策，不执行目标方法。
 * <p>
 * 拒绝结果交由 Spring Security 原生拦截器执行。通过后仅将可信事实存入本次 Spring 方法调用的私有属性，不修改线程上下文，不管理业务事务或锁。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class RequiresPermissionAuthorizationManager implements AuthorizationManager<MethodInvocation> {

	private final Optional<CredentialService> credentialService;

	private final PermissionEvaluator permissionEvaluator;

	private final ResourcePermissionChecker resourcePermissionChecker;

	private final AuthenticationTrustResolver authenticationTrustResolver = new AuthenticationTrustResolverImpl();

	/**
	 * 装配功能权限判定与单条资源权限检查。
	 * @param credentialService 外部调用授权通过后复核凭据版本
	 * @param permissionEvaluator 功能权限执行能力
	 * @param resourcePermissionChecker 只读资源与数据范围检查
	 */
	public RequiresPermissionAuthorizationManager(PermissionEvaluator permissionEvaluator,
			ResourcePermissionChecker resourcePermissionChecker, Optional<CredentialService> credentialService) {
		this.credentialService = credentialService;
		this.permissionEvaluator = permissionEvaluator;
		this.resourcePermissionChecker = resourcePermissionChecker;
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
		if (permission == null || !PermissionDefinition.isValidCode(permission.value())) {
			throw new IllegalStateException("权限声明缺失或编码不合法");
		}
		try {
			this.permissionEvaluator.checkPermission(permission.value());
			var dependencies = AnnotatedElementUtils.findMergedAnnotation(entryMethod, PermissionDependencies.class);
			if (dependencies == null)
				dependencies = AnnotatedElementUtils.findMergedAnnotation(invocation.getMethod(),
						PermissionDependencies.class);
			if (dependencies != null) {
				for (String required : dependencies.value()) {
					if (!PermissionDefinition.isValidCode(required)) {
						throw new IllegalStateException("关联权限编码不合法");
					}
					this.permissionEvaluator.checkPermission(required);
				}
			}
			AuthorizationMetadataDTO checked = this.resourcePermissionChecker.check(permission, entryMethod,
					invocation.getArguments());
			if (authentication.get() instanceof ExternalAuthentication external) {
				this.credentialService.orElseThrow().recordUse(external.credential(), external.getPrincipal());
			}
			AuthorizationInvocationAttributes.setMetadata(invocation, checked);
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
