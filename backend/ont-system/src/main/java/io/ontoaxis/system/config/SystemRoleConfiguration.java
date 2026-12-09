package io.ontoaxis.system.config;

import java.util.Optional;

import io.ontoaxis.platform.config.DataChangeConfiguration;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.system.repository.IdentityMappingRepository;
import io.ontoaxis.system.repository.PermissionRepository;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.repository.SubjectRoleRepository;
import io.ontoaxis.system.repository.impl.JooqIdentityMappingRepository;
import io.ontoaxis.system.repository.impl.JooqPermissionRepository;
import io.ontoaxis.system.repository.impl.JooqRolePermissionRepository;
import io.ontoaxis.system.repository.impl.JooqRoleRepository;
import io.ontoaxis.system.repository.impl.JooqSubjectRoleRepository;
import io.ontoaxis.system.service.AdministratorService;
import io.ontoaxis.system.service.RoleChangeService;
import io.ontoaxis.system.service.RoleService;
import io.ontoaxis.system.service.impl.DefaultAdministratorService;
import io.ontoaxis.system.service.impl.DefaultRoleChangeService;
import io.ontoaxis.system.service.impl.DefaultRoleService;
import org.jooq.DSLContext;

import org.springframework.context.annotation.Bean;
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
@Import(DataChangeConfiguration.class)

public class SystemRoleConfiguration {

	/**
	 * 装配角色定义仓储。
	 * @param dslContext 业务事务共享的数据源上下文；缺少时查询不授予权限、写入拒绝执行
	 * @return 职责独立的持久化协作者
	 */
	@Bean
	RoleRepository roleRepository(Optional<DSLContext> dslContext) {
		return new JooqRoleRepository(dslContext);
	}

	/**
	 * 装配权限定义仓储。
	 * @param dslContext 业务事务共享的数据源上下文；缺少时查询不授予权限、写入拒绝执行
	 * @return 职责独立的持久化协作者
	 */
	@Bean
	PermissionRepository permissionRepository(Optional<DSLContext> dslContext) {
		return new JooqPermissionRepository(dslContext);
	}

	/**
	 * 装配身份角色关联仓储。
	 * @param dslContext 业务事务共享的数据源上下文；缺少时查询不授予权限、写入拒绝执行
	 * @return 职责独立的持久化协作者
	 */
	@Bean
	SubjectRoleRepository subjectRoleRepository(Optional<DSLContext> dslContext) {
		return new JooqSubjectRoleRepository(dslContext);
	}

	/**
	 * 装配角色权限关联仓储。
	 * @param dslContext 业务事务共享的数据源上下文；缺少时查询不授予权限、写入拒绝执行
	 * @return 职责独立的持久化协作者
	 */
	@Bean
	RolePermissionRepository rolePermissionRepository(Optional<DSLContext> dslContext) {
		return new JooqRolePermissionRepository(dslContext);
	}

	/**
	 * 装配外部身份引用仓储。
	 * @param dslContext 业务事务共享的数据源上下文；缺少时查询不授予权限、写入拒绝执行
	 * @return 职责独立的持久化协作者
	 */
	@Bean
	IdentityMappingRepository identityMappingRepository(Optional<DSLContext> dslContext) {
		return new JooqIdentityMappingRepository(dslContext);
	}

	/**
	 * 装配特殊角色业务变更发布能力。
	 * @param roleRepository 角色定义快照
	 * @param rolePermissionRepository 当前角色权限快照
	 * @param dataChangePublisher 通用变更发布能力
	 * @return 发布完整角色变更事实的业务协作能力
	 */
	@Bean
	RoleChangeService roleChangeService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, DataChangePublisher dataChangePublisher) {
		return new DefaultRoleChangeService(roleRepository, rolePermissionRepository, dataChangePublisher);
	}

	/**
	 * 装配通用角色查询及可信引导关联服务。
	 * @param roleRepository 角色定义仓储
	 * @param subjectRoleRepository 身份角色关联仓储
	 * @param rolePermissionRepository 角色权限关联查询
	 * @param roleChangeService 成功授权审计
	 * @return 供准入和初始化共用的角色服务
	 */
	@Bean
	RoleService roleService(RoleRepository roleRepository, SubjectRoleRepository subjectRoleRepository,
			RolePermissionRepository rolePermissionRepository, RoleChangeService roleChangeService) {
		return new DefaultRoleService(roleRepository, subjectRoleRepository, rolePermissionRepository,
				roleChangeService);
	}

	/**
	 * 装配管理员角色语义入口。
	 * @param roleService 通用角色服务
	 * @return 管理员查询和首次绑定服务
	 */
	@Bean
	AdministratorService administratorService(RoleService roleService) {
		return new DefaultAdministratorService(roleService);
	}

}
