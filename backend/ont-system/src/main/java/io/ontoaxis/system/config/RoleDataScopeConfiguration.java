package io.ontoaxis.system.config;

import java.util.Optional;

import io.ontoaxis.platform.config.DataChangeConfiguration;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.platform.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.system.repository.RoleDataScopeRepository;
import io.ontoaxis.system.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.repository.impl.JooqRoleDataScopeRepository;
import io.ontoaxis.system.repository.impl.JooqRoleDataScopeTargetRepository;
import io.ontoaxis.system.service.RoleDataScopeService;
import io.ontoaxis.system.service.RoleDataScopeWriter;
import io.ontoaxis.system.service.impl.DefaultRoleDataScopeService;
import io.ontoaxis.system.service.impl.DefaultRoleDataScopeWriter;
import org.jooq.DSLContext;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 按职责装配数据范围定义、目标、事务写入及运行时范围解析。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@Import(DataChangeConfiguration.class)

public class RoleDataScopeConfiguration {

	/**
	 * 装配定义仓储。
	 * @param dslContext 业务数据源
	 * @return 范围仓储
	 */
	@Bean
	RoleDataScopeRepository roleDataScopeRepository(Optional<DSLContext> dslContext) {
		return new JooqRoleDataScopeRepository(dslContext);
	}

	/**
	 * 装配目标仓储。
	 * @param dslContext 业务数据源
	 * @return 目标仓储
	 */
	@Bean
	RoleDataScopeTargetRepository roleDataScopeTargetRepository(Optional<DSLContext> dslContext) {
		return new JooqRoleDataScopeTargetRepository(dslContext);
	}

	/**
	 * 装配事务写入。
	 * @param roles 角色
	 * @param scopes 范围
	 * @param targets 目标
	 * @param dataChangePublisher 变更通知
	 * @return 写入器
	 */
	@Bean
	RoleDataScopeWriter roleDataScopeWriter(RoleRepository roles, RoleDataScopeRepository scopes,
			RoleDataScopeTargetRepository targets, DataChangePublisher dataChangePublisher) {
		return new DefaultRoleDataScopeWriter(roles, scopes, targets, dataChangePublisher);
	}

	/**
	 * 装配范围管理。
	 * @param roles 角色
	 * @param scopes 范围
	 * @param targets 目标
	 * @param subjects 成员
	 * @param identities 当前身份
	 * @param directory 实时目录
	 * @param writer 事务写入
	 * @return 管理用例
	 */
	@Bean
	RoleDataScopeService roleDataScopeService(RoleRepository roles, RoleDataScopeRepository scopes,
			RoleDataScopeTargetRepository targets, IdentityPlatformDirectory directory, RoleDataScopeWriter writer) {
		return new DefaultRoleDataScopeService(roles, scopes, targets, directory, writer);
	}

}
