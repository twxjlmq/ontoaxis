package io.ontoaxis.access.config;

import io.ontoaxis.access.service.impl.DefaultAuthorizationService;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 装配 access 模块的普通组件及安全扩展。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = DefaultAuthorizationService.class)
@Import({ IdentityPlatformConfiguration.class, PermissionInterceptionConfiguration.class })
public class AccessAuthorizationConfiguration {

}
