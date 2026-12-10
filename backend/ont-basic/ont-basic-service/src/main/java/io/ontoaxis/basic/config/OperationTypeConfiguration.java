package io.ontoaxis.basic.config;

import io.ontoaxis.core.config.DataChangeConfiguration;
import io.ontoaxis.basic.service.impl.DefaultOperationTypeService;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 装配系统操作类型管理用例，权限目录由 Controller 注解统一收集。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@org.springframework.context.annotation.ComponentScan(basePackageClasses = DefaultOperationTypeService.class,
		useDefaultFilters = false,
		includeFilters = @org.springframework.context.annotation.ComponentScan.Filter(
				type = org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
				classes = DefaultOperationTypeService.class))
@Import({ DataChangeConfiguration.class, SystemPersistenceConfiguration.class })
public class OperationTypeConfiguration {

}
