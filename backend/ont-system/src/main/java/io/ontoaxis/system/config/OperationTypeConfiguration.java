package io.ontoaxis.system.config;

import java.util.Optional;

import io.ontoaxis.platform.config.DataChangeConfiguration;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.system.repository.impl.JooqMenuRepository;
import io.ontoaxis.system.repository.impl.JooqOperationTypeRepository;
import io.ontoaxis.system.service.OperationTypeService;
import io.ontoaxis.system.service.impl.DefaultOperationTypeService;
import org.jooq.DSLContext;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 装配系统操作类型管理用例，权限目录由 Controller 注解统一收集。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@Import(DataChangeConfiguration.class)
public class OperationTypeConfiguration {

	/**
	 * 装配统一操作类型用例。
	 * @param dslContext 业务数据源
	 * @param dataChangePublisher 提交后变更通知
	 * @return 操作类型用例
	 */
	@Bean
	OperationTypeService operationTypeService(Optional<DSLContext> dslContext,
			DataChangePublisher dataChangePublisher) {
		return new DefaultOperationTypeService(new JooqOperationTypeRepository(dslContext),
				new JooqMenuRepository(dslContext), dataChangePublisher);
	}

}
