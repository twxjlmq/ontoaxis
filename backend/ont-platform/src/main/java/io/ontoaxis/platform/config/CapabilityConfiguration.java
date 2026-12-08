package io.ontoaxis.platform.config;

import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.PermissionAnnotationScanner;

import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 装配权限注解目录，在单例完成后收集，避免提前创建 Controller 形成依赖循环。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
public class CapabilityConfiguration {

	/**
	 * 创建延迟收集且不可变发布的权限目录。
	 * @param beanFactory 当前实际装配的 Bean 定义
	 * @return 生命周期内自动完成的目录
	 */
	@Bean
	CapabilityRegistry capabilityRegistry(ConfigurableListableBeanFactory beanFactory) {
		return new CapabilityRegistry(new PermissionAnnotationScanner(beanFactory));
	}

}
