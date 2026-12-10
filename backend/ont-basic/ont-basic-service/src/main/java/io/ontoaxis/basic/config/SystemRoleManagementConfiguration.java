package io.ontoaxis.basic.config;

import java.util.Optional;

import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.core.capability.CapabilityRegistry;
import io.ontoaxis.core.config.DataChangeConfiguration;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.basic.integration.authorization.RolePermissionDataProvider;
import io.ontoaxis.basic.integration.authorization.SystemAuthorizationDataProvider;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.repository.PermissionRepository;
import io.ontoaxis.basic.repository.RoleDataScopeRepository;
import io.ontoaxis.basic.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepository;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.basic.service.impl.DefaultIdentityDirectoryService;
import io.ontoaxis.basic.service.impl.DefaultIdentityPlatformManagementService;
import io.ontoaxis.basic.service.impl.DefaultPermissionCatalogService;
import io.ontoaxis.basic.service.impl.DefaultRoleManagementService;
import io.ontoaxis.basic.service.impl.DefaultRoleMemberService;
import io.ontoaxis.basic.service.impl.DefaultRolePermissionService;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 按职责装配角色定义、权限、成员、实时鉴权和身份目录，启动同步独立执行。
 * <p>
 * 各写服务拥有完整事务，控制器直接使用对应服务；不保留万能管理门面。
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
				classes = { DefaultRoleManagementService.class, DefaultRolePermissionService.class,
						DefaultRoleMemberService.class, DefaultIdentityPlatformManagementService.class }))
@Import({ SystemPersistenceConfiguration.class, DataChangeConfiguration.class, RoleDataScopeConfiguration.class })
public class SystemRoleManagementConfiguration {

	/**
	 * 装配PermissionCatalogService对应的独立职责。
	 * @param permissionRepository 权限目录持久化
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param entityManagerFactory 可缺省业务数据源
	 * @param capabilityRegistry 可信模块能力声明
	 * @return PermissionCatalogService业务能力
	 */
	@Bean
	PermissionCatalogService permissionCatalogService(PermissionRepository permissionRepository,
			RoleRepository roleRepository, RolePermissionRepository rolePermissionRepository,
			Optional<EntityManagerFactory> entityManagerFactory, Optional<CapabilityRegistry> capabilityRegistry) {
		return new DefaultPermissionCatalogService(permissionRepository, roleRepository, rolePermissionRepository,
				entityManagerFactory.isPresent(), capabilityRegistry);
	}

	/**
	 * 装配IdentityDirectoryService对应的独立职责。
	 * @param identityMappingRepository 外部身份映射
	 * @param entityManagerFactory 可缺省业务数据源
	 * @return IdentityDirectoryService业务能力
	 */
	@Bean
	IdentityDirectoryService identityDirectoryService(IdentityMappingRepository identityMappingRepository,
			Optional<EntityManagerFactory> entityManagerFactory) {
		return new DefaultIdentityDirectoryService(identityMappingRepository, entityManagerFactory.isPresent());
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

	/** 装配系统授权配置技术读取端，不承担请求权限执行。 */
	@Bean
	AuthorizationDataProvider authorizationDataProvider(RolePermissionRepository permissions,
			SubjectRoleRepository subjects, RoleDataScopeRepository scopes, RoleDataScopeTargetRepository targets,
			PermissionCatalogService catalog) {
		return new SystemAuthorizationDataProvider(permissions, subjects, scopes, targets, catalog);
	}

	/**
	 * 提供角色的只读可信事实，不包含访问判断。
	 * @param roleRepository 角色定义
	 * @param rolePermissionRepository 角色权限关联
	 * @param permissionRepository 权限启用状态
	 * @param permissionCatalogService 当前能力目录
	 * @return 角色资源数据来源
	 */
	@Bean
	RolePermissionDataProvider rolePermissionDataProvider(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, PermissionRepository permissionRepository,
			PermissionCatalogService permissionCatalogService) {
		return new RolePermissionDataProvider(roleRepository, rolePermissionRepository, permissionRepository,
				permissionCatalogService);
	}

}
