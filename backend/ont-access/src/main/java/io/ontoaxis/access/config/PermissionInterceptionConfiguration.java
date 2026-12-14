package io.ontoaxis.access.config;

import io.ontoaxis.access.security.permission.AuthorizationMetadataContextInterceptor;
import io.ontoaxis.access.security.permission.RequiresPermissionAuthorizationManager;
import io.ontoaxis.access.security.permission.ResourcePermissionChecker;
import io.ontoaxis.access.security.permission.ThreadLocalAuthorizationMetadataContext;
import io.ontoaxis.core.security.permission.RequiresPermission;

import org.springframework.aop.Pointcut;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * 装配统一功能与数据权限拦截，不注册具体业务操作策略或枚举。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = ResourcePermissionChecker.class)
@EnableMethodSecurity
public class PermissionInterceptionConfiguration {

	private static final Pointcut REQUIRES_PERMISSION_POINTCUT = new AnnotationMatchingPointcut(null,
			RequiresPermission.class, true);

	/**
	 * 注册 Spring 原生方法拦截器，先于入口上下文及原生 PreAuthorize 执行。
	 * @param managers 延迟获取授权管理器
	 * @param applicationEventPublisher 标准 Spring 安全授权事件发布入口
	 * @return 执行授权结果的原生拦截器
	 */
	@Bean
	@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
	static AuthorizationManagerBeforeMethodInterceptor requiresPermissionInterceptor(
			ObjectProvider<RequiresPermissionAuthorizationManager> managers,
			ApplicationEventPublisher applicationEventPublisher) {
		AuthorizationManagerBeforeMethodInterceptor interceptor = new AuthorizationManagerBeforeMethodInterceptor(
				REQUIRES_PERMISSION_POINTCUT,
				(authentication, invocation) -> managers.getObject().authorize(authentication, invocation));
		interceptor.setOrder(100);
		interceptor.setAuthorizationEventPublisher(new SpringAuthorizationEventPublisher(applicationEventPublisher));
		return interceptor;
	}

	/**
	 * 只在授权通过后建立上下文，不重复执行授权判断。
	 * @param authorizationContext 可信入口事实作用域
	 * @return 执行顺序在授权之后、PreAuthorize 之前的上下文适配
	 */
	@Bean
	@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
	static DefaultPointcutAdvisor authorizationContextAdvisor(
			ThreadLocalAuthorizationMetadataContext authorizationContext) {
		DefaultPointcutAdvisor advisor = new DefaultPointcutAdvisor(REQUIRES_PERMISSION_POINTCUT,
				new AuthorizationMetadataContextInterceptor(authorizationContext));
		advisor.setOrder(110);
		return advisor;
	}

}
