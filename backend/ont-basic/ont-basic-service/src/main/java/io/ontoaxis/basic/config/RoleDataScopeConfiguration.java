package io.ontoaxis.basic.config;

import io.ontoaxis.core.config.DataChangeConfiguration;
import io.ontoaxis.basic.service.impl.DefaultRoleDataScopeService;
import io.ontoaxis.basic.service.impl.DefaultRoleDataScopeWriter;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 按职责装配数据范围定义、目标、事务写入及运行时范围解析。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@org.springframework.context.annotation.ComponentScan(basePackages = "io.ontoaxis.basic.service.impl",
		useDefaultFilters = false,
		includeFilters = @org.springframework.context.annotation.ComponentScan.Filter(
				type = org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
				classes = { DefaultRoleDataScopeWriter.class, DefaultRoleDataScopeService.class }))
@Import({ DataChangeConfiguration.class, SystemPersistenceConfiguration.class })

public class RoleDataScopeConfiguration {

}
