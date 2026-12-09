package io.ontoaxis.system.config;

import java.util.Optional;

import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.event.DataChangeConsumer;
import io.ontoaxis.system.repository.impl.JooqOperationAuditRepository;
import io.ontoaxis.system.service.impl.DefaultOperationAuditService;
import io.ontoaxis.system.service.impl.SystemOperationAuditConsumer;
import org.jooq.DSLContext;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 独立装配统一管理审计，不依赖角色或菜单服务，避免跨模块装配循环。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
public class OperationAuditConfiguration {

	/**
	 * 装配始终存在、独立事务的审计持久化能力。
	 * @param dslContext 可缺省的业务数据库上下文
	 * @return 独立提交且不修改业务事务的审计服务
	 */
	@Bean
	OperationAuditService operationAuditService(Optional<DSLContext> dslContext) {
		return new DefaultOperationAuditService(new JooqOperationAuditRepository(dslContext));
	}

	/**
	 * 注册独立数据库审计消费者，不影响日志等其他消费者。
	 * @param operationAuditService 审计持久化用例
	 * @return 本模块的白名单审计消费者
	 */
	@Bean
	DataChangeConsumer systemOperationAuditConsumer(OperationAuditService operationAuditService) {
		return new SystemOperationAuditConsumer(operationAuditService);
	}

}
