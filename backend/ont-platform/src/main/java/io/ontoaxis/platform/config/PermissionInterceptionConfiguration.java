package io.ontoaxis.platform.config;

import io.ontoaxis.platform.security.permission.PermissionAdvisor;
import io.ontoaxis.platform.security.permission.PermissionEvaluator;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 注册权限代理基础设施，固定先开启事务再执行权限拦截。
 * <p>
 * 不配置 HTTP 访问规则；写授权实现必须拒绝无事务调用。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement(order = 0)
public class PermissionInterceptionConfiguration {

	/**
	 * 注册基础设施 advisor，由 Spring 的自动代理创建器应用。
	 * @param permissionEvaluators 延迟查找业务授权实现
	 * @return 权限方法拦截器
	 */
	@Bean
	@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
	static PermissionAdvisor permissionAdvisor(ObjectProvider<PermissionEvaluator> permissionEvaluators) {
		return new PermissionAdvisor(permissionEvaluators);
	}

}
