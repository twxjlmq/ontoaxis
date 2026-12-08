package io.ontoaxis.access.config;

import io.ontoaxis.access.security.permission.DefaultCheckedEntryContext;
import io.ontoaxis.access.security.permission.PermissionAdvisor;
import io.ontoaxis.access.security.permission.ResourcePermissionChecker;
import io.ontoaxis.access.security.permission.RoleManagementAuthorization;
import io.ontoaxis.access.service.DataScopeService;
import io.ontoaxis.platform.security.authorization.AuthorizationService;
import io.ontoaxis.platform.security.identity.CurrentIdentityProvider;
import io.ontoaxis.platform.security.permission.PermissionEvaluator;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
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

	/**
	 * 注册基础设施拦截器，延迟获取普通访问组件。
	 * @param permissionEvaluators 功能权限判定
	 * @param resourcePermissionCheckers 统一资源检查
	 * @param checkedEntryContext 当前入口结果
	 * @return 方法权限拦截器
	 */
	@Bean
	@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
	static PermissionAdvisor permissionAdvisor(ObjectProvider<PermissionEvaluator> permissionEvaluators,
			ObjectProvider<ResourcePermissionChecker> resourcePermissionCheckers,
			DefaultCheckedEntryContext checkedEntryContext) {
		return new PermissionAdvisor(permissionEvaluators, resourcePermissionCheckers, checkedEntryContext);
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
	DefaultCheckedEntryContext checkedEntryContext() {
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
