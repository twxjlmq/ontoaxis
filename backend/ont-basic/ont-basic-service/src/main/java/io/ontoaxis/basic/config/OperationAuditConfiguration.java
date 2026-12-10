package io.ontoaxis.basic.config;

import io.ontoaxis.core.audit.OperationAuditService;
import io.ontoaxis.basic.service.impl.DefaultOperationAuditService;
import io.ontoaxis.basic.service.impl.SystemOperationAuditListener;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 独立装配统一管理审计，不依赖角色或菜单服务，避免跨模块装配循环。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@org.springframework.context.annotation.ComponentScan(basePackages = "io.ontoaxis.basic.service.impl",
		useDefaultFilters = false,
		includeFilters = @org.springframework.context.annotation.ComponentScan.Filter(
				type = org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
				classes = { DefaultOperationAuditService.class }))
@Import(SystemPersistenceConfiguration.class)
public class OperationAuditConfiguration {

	/**
	 * 注册独立数据库审计消费者，不影响日志等其他消费者。
	 * @param operationAuditService 审计持久化用例
	 * @return 本模块的白名单审计消费者
	 */
	@Bean
	SystemOperationAuditListener systemOperationAuditListener(OperationAuditService operationAuditService) {
		return new SystemOperationAuditListener(operationAuditService);
	}

}
