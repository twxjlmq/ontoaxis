package io.ontoaxis.access.config;

import io.ontoaxis.access.security.permission.CheckedEntryContextInterceptor;
import io.ontoaxis.access.security.permission.DefaultCheckedEntryContext;
import io.ontoaxis.access.security.permission.RequiresPermissionAuthorizationManager;
import io.ontoaxis.access.security.permission.ResourcePermissionChecker;
import io.ontoaxis.access.security.permission.RoleManagementAuthorization;
import io.ontoaxis.access.service.DataScopeService;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionEvaluator;
import io.ontoaxis.core.security.permission.RequiresPermission;

import org.springframework.aop.Pointcut;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 装配统一功能与数据权限拦截，不注册具体业务操作策略或枚举。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableTransactionManagement(order = 0)
public class PermissionInterceptionConfiguration {

	private static final Pointcut REQUIRES_PERMISSION_POINTCUT = new AnnotationMatchingPointcut(null,
			RequiresPermission.class, true);

	/**
	 * 装配授权决策，不在本类实现鉴权规则或提前创建业务数据来源。
	 * @param permissionEvaluators 功能权限判定
	 * @param resourcePermissionCheckers 目标事实及数据范围检查
	 * @return Spring 方法授权管理器
	 */
	@Bean
	RequiresPermissionAuthorizationManager requiresPermissionAuthorizationManager(
			ObjectProvider<PermissionEvaluator> permissionEvaluators,
			ObjectProvider<ResourcePermissionChecker> resourcePermissionCheckers) {
		return new RequiresPermissionAuthorizationManager(permissionEvaluators, resourcePermissionCheckers);
	}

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
	 * @param checkedEntryContext 可信入口事实作用域
	 * @return 执行顺序在授权之后、PreAuthorize 之前的上下文适配
	 */
	@Bean
	@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
	static DefaultPointcutAdvisor checkedEntryContextAdvisor(DefaultCheckedEntryContext checkedEntryContext) {
		DefaultPointcutAdvisor advisor = new DefaultPointcutAdvisor(REQUIRES_PERMISSION_POINTCUT,
				new CheckedEntryContextInterceptor(checkedEntryContext));
		advisor.setOrder(110);
		return advisor;
	}

	/**
	 * 统一资源检查只按注解声明定位数据，不要求其它功能预先注册策略。
	 * @param beanFactory 显式数据来源 Bean 查找
	 * @param authorizationServices 当前可信授权
	 * @param dataScopeServices 数据范围计算
	 * @return 统一资源检查器
	 */
	@Bean
	ResourcePermissionChecker resourcePermissionChecker(BeanFactory beanFactory,
			ObjectProvider<AuthorizationService> authorizationServices,
			ObjectProvider<DataScopeService> dataScopeServices) {
		return new ResourcePermissionChecker(beanFactory, authorizationServices, dataScopeServices);
	}

	/**
	 * @return 可嵌套恢复的可信入口结果上下文
	 */
	@Bean
	@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
	static DefaultCheckedEntryContext checkedEntryContext() {
		return new DefaultCheckedEntryContext();
	}

	/**
	 * 注册敏感角色管理的独立原生方法授权，通用注解精简时不丢失已有保护。
	 * @param beanFactory 角色只读事实入口
	 * @param authorizations 当前请求授权
	 * @param identities 可信身份源
	 * @return Spring Security表达式中的具名授权组件
	 */
	@Bean
	RoleManagementAuthorization roleManagementAuthorization(BeanFactory beanFactory,
			ObjectProvider<AuthorizationService> authorizations, ObjectProvider<CurrentIdentityProvider> identities) {
		return new RoleManagementAuthorization(beanFactory, authorizations, identities);
	}

}
