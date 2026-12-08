package io.ontoaxis.system.config;

import java.util.Optional;

import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.system.repository.impl.JooqOperationAuditRepository;
import io.ontoaxis.system.service.impl.DefaultOperationAuditService;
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
	 * 装配始终存在、写入失败关闭的同步审计能力。
	 * @param dslContext 可缺省的业务数据库上下文
	 * @return 在调用方事务中写入的审计服务
	 */
	@Bean
	OperationAuditService operationAuditService(Optional<DSLContext> dslContext) {
		return new DefaultOperationAuditService(new JooqOperationAuditRepository(dslContext));
	}

}
