package io.ontoaxis.basic.config;

import io.ontoaxis.core.config.DataChangeConfiguration;
import io.ontoaxis.basic.service.impl.DefaultAdministratorService;
import io.ontoaxis.basic.service.impl.DefaultRoleService;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 装配职责独立的访问管理仓储以及共用的角色服务。
 * <p>
 * 登录准入、首次初始化和管理用例使用同一组仓储；此配置不依赖管理页面或能力目录。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@org.springframework.context.annotation.ComponentScan(basePackages = "io.ontoaxis.basic.service.impl",
		useDefaultFilters = false,
		includeFilters = @org.springframework.context.annotation.ComponentScan.Filter(
				type = org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
				classes = { DefaultRoleService.class, DefaultAdministratorService.class }))
@Import({ DataChangeConfiguration.class, SystemPersistenceConfiguration.class })

public class SystemRoleConfiguration {

}
