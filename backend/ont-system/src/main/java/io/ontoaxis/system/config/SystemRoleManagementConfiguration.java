package io.ontoaxis.system.config;

import java.util.Optional;

import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.config.DataChangeConfiguration;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.platform.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.platform.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.system.integration.authorization.RolePermissionDataProvider;
import io.ontoaxis.system.integration.authorization.SystemAuthorizationDataProvider;
import io.ontoaxis.system.repository.IdentityMappingRepository;
import io.ontoaxis.system.repository.PermissionRepository;
import io.ontoaxis.system.repository.RoleDataScopeRepository;
import io.ontoaxis.system.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.repository.SubjectRoleRepository;
import io.ontoaxis.system.service.IdentityDirectoryService;
import io.ontoaxis.system.service.IdentityPlatformManagementService;
import io.ontoaxis.system.service.PermissionCatalogService;
import io.ontoaxis.system.service.RoleChangeService;
import io.ontoaxis.system.service.RoleManagementService;
import io.ontoaxis.system.service.RoleMemberService;
import io.ontoaxis.system.service.RolePermissionService;
import io.ontoaxis.system.service.impl.DefaultIdentityDirectoryService;
import io.ontoaxis.system.service.impl.DefaultIdentityPlatformManagementService;
import io.ontoaxis.system.service.impl.DefaultPermissionCatalogService;
import io.ontoaxis.system.service.impl.DefaultRoleManagementService;
import io.ontoaxis.system.service.impl.DefaultRoleMemberService;
import io.ontoaxis.system.service.impl.DefaultRolePermissionService;
import org.jooq.DSLContext;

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
@Import({ DataChangeConfiguration.class, RoleDataScopeConfiguration.class })
public class SystemRoleManagementConfiguration {

	/**
	 * 装配PermissionCatalogService对应的独立职责。
	 * @param permissionRepository 权限目录持久化
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param dslContext 可缺省业务数据源
	 * @param capabilityRegistry 可信模块能力声明
	 * @return PermissionCatalogService业务能力
	 */
	@Bean
	PermissionCatalogService permissionCatalogService(PermissionRepository permissionRepository,
			RoleRepository roleRepository, RolePermissionRepository rolePermissionRepository,
			Optional<DSLContext> dslContext, Optional<CapabilityRegistry> capabilityRegistry) {
		return new DefaultPermissionCatalogService(permissionRepository, roleRepository, rolePermissionRepository,
				dslContext.isPresent(), capabilityRegistry);
	}

	/**
	 * 装配RoleManagementService对应的独立职责。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param subjectRoleRepository 身份角色关联
	 * @param dataChangePublisher 通用变更通知
	 * @return RoleManagementService业务能力
	 */
	@Bean
	RoleManagementService roleManagementService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, SubjectRoleRepository subjectRoleRepository,

			DataChangePublisher dataChangePublisher) {
		return new DefaultRoleManagementService(roleRepository, rolePermissionRepository, subjectRoleRepository,
				dataChangePublisher);
	}

	/**
	 * 装配RolePermissionService对应的独立职责。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param permissionCatalogService 代码声明权限目录
	 * @param roleChangeService 角色业务变更通知
	 * @return RolePermissionService业务能力
	 */
	@Bean
	RolePermissionService rolePermissionService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, PermissionCatalogService permissionCatalogService,

			RoleChangeService roleChangeService) {
		return new DefaultRolePermissionService(roleRepository, rolePermissionRepository, permissionCatalogService,
				roleChangeService);
	}

	/**
	 * 装配RoleMemberService对应的独立职责。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param subjectRoleRepository 身份角色关联
	 * @param identityMappingRepository 已登记身份查询
	 * @param roleChangeService 角色业务变更通知
	 * @return RoleMemberService业务能力
	 */
	@Bean
	RoleMemberService roleMemberService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, SubjectRoleRepository subjectRoleRepository,
			IdentityMappingRepository identityMappingRepository, RoleChangeService roleChangeService) {
		return new DefaultRoleMemberService(roleRepository, rolePermissionRepository, subjectRoleRepository,
				identityMappingRepository, roleChangeService);
	}

	/**
	 * 装配IdentityDirectoryService对应的独立职责。
	 * @param identityMappingRepository 外部身份映射
	 * @param dslContext 可缺省业务数据源
	 * @return IdentityDirectoryService业务能力
	 */
	@Bean
	IdentityDirectoryService identityDirectoryService(IdentityMappingRepository identityMappingRepository,
			Optional<DSLContext> dslContext) {
		return new DefaultIdentityDirectoryService(identityMappingRepository, dslContext.isPresent());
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

	/** 装配目录候选管理业务入口。 */
	@Bean
	IdentityPlatformManagementService identityPlatformManagementService(IdentityPlatformDirectory directory) {
		return new DefaultIdentityPlatformManagementService(directory);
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
