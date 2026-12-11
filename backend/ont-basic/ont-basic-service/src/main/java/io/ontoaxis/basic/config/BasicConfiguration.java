package io.ontoaxis.basic.config;

import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.core.config.DataChangeConfiguration;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 定义基础模块的扫描与持久化边界，普通组件由 Spring 自动注入。
 * <p>
 * 仅保留实体映射、启动权限目录同步及 Hibernate 校验；首次初始化开关由 {@link SystemInitializationConfiguration}
 * 独立管理。不按角色、菜单等业务逐个创建配置类。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackages = { "io.ontoaxis.basic.repository.impl", "io.ontoaxis.basic.service.impl",
		"io.ontoaxis.basic.integration.authorization" })
@EntityScan(basePackageClasses = SysRole.class)
@Import(DataChangeConfiguration.class)
public class BasicConfiguration {

	/**
	 * @return 由 Flyway 管理 DDL，Hibernate 仅校验映射。
	 */
	@Bean
	HibernatePropertiesCustomizer validateBasicSchema() {
		return properties -> properties.putIfAbsent("hibernate.hbm2ddl.auto", "validate");
	}

	/**
	 * 在应用启动时同步可信代码声明，不经用户管理入口执行。
	 * @param permissionCatalogService 代码声明目录及同步服务
	 * @return 启动同步任务
	 */
	@Bean
	ApplicationRunner systemCapabilitySynchronization(PermissionCatalogService permissionCatalogService) {
		return arguments -> permissionCatalogService.synchronizeCapabilities();
	}

}
