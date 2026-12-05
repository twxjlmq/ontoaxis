package io.ontoaxis.access.config;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.access.repository.AuthorizationWriteLock;
import io.ontoaxis.access.repository.IdentityMappingRepository;
import io.ontoaxis.access.repository.PermissionRepository;
import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.access.repository.RoleRepository;
import io.ontoaxis.access.repository.SubjectRoleRepository;
import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.access.service.DefaultAuthorizationService;
import io.ontoaxis.access.service.DefaultRoleManagementService;
import io.ontoaxis.access.service.DefaultRoleMemberService;
import io.ontoaxis.access.service.DefaultRolePermissionService;
import io.ontoaxis.access.service.IdentityDirectoryService;
import io.ontoaxis.access.service.OidcIdentityProvider;
import io.ontoaxis.access.service.PermissionCatalogService;
import io.ontoaxis.access.service.RoleAuditService;
import io.ontoaxis.access.service.RoleDelegationPolicy;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RoleMemberService;
import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.ModuleCapabilityProvider;
import io.ontoaxis.platform.capability.NavigationEntry;
import io.ontoaxis.platform.capability.PermissionDefinition;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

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
public class AccessManagementConfiguration {

	/**
	 * 装配OidcIdentityProvider对应的独立职责。
	 * @param clientRegistrationRepository 可缺省的可信身份源配置
	 * @return OidcIdentityProvider业务能力
	 */
	@Bean
	OidcIdentityProvider oidcIdentityProvider(Optional<ClientRegistrationRepository> clientRegistrationRepository) {
		return new OidcIdentityProvider(clientRegistrationRepository);
	}

	/**
	 * 装配PermissionCatalogService对应的独立职责。
	 * @param permissionRepository 权限目录持久化
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param authorizationWriteLock 授权变更事务锁与数据库可用性
	 * @param capabilityRegistry 可信模块能力声明
	 * @return PermissionCatalogService业务能力
	 */
	@Bean
	PermissionCatalogService permissionCatalogService(PermissionRepository permissionRepository,
			RoleRepository roleRepository, RolePermissionRepository rolePermissionRepository,
			AuthorizationWriteLock authorizationWriteLock, Optional<CapabilityRegistry> capabilityRegistry) {
		return new PermissionCatalogService(permissionRepository, roleRepository, rolePermissionRepository,
				authorizationWriteLock, capabilityRegistry);
	}

	/**
	 * 装配AuthorizationService对应的独立职责。
	 * @param rolePermissionRepository 角色权限关联
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param permissionCatalogService 代码声明权限目录
	 * @param authorizationWriteLock 授权变更事务锁与数据库可用性
	 * @return AuthorizationService业务能力
	 */
	@Bean
	AuthorizationService authorizationService(RolePermissionRepository rolePermissionRepository,
			OidcIdentityProvider oidcIdentityProvider, PermissionCatalogService permissionCatalogService,
			AuthorizationWriteLock authorizationWriteLock) {
		return new DefaultAuthorizationService(rolePermissionRepository, oidcIdentityProvider, permissionCatalogService,
				authorizationWriteLock);
	}

	/**
	 * 装配RoleDelegationPolicy对应的独立职责。
	 * @param authorizationService 实时权限门禁及授权写锁
	 * @param permissionCatalogService 代码声明权限目录
	 * @param permissionRepository 权限启用状态查询
	 * @return RoleDelegationPolicy业务能力
	 */
	@Bean
	RoleDelegationPolicy roleDelegationPolicy(AuthorizationService authorizationService,
			PermissionCatalogService permissionCatalogService, PermissionRepository permissionRepository) {
		return new RoleDelegationPolicy(authorizationService, permissionCatalogService, permissionRepository);
	}

	/**
	 * 装配RoleManagementService对应的独立职责。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param subjectRoleRepository 身份角色关联
	 * @param authorizationService 实时权限门禁及授权写锁
	 * @param roleDelegationPolicy 统一角色权限委派规则
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param roleAuditService 角色白名单审计与提交后日志
	 * @return RoleManagementService业务能力
	 */
	@Bean
	RoleManagementService roleManagementService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, SubjectRoleRepository subjectRoleRepository,
			AuthorizationService authorizationService, RoleDelegationPolicy roleDelegationPolicy,
			OidcIdentityProvider oidcIdentityProvider, RoleAuditService roleAuditService) {
		return new DefaultRoleManagementService(roleRepository, rolePermissionRepository, subjectRoleRepository,
				authorizationService, roleDelegationPolicy, oidcIdentityProvider, roleAuditService);
	}

	/**
	 * 装配RolePermissionService对应的独立职责。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param authorizationService 实时权限门禁及授权写锁
	 * @param permissionCatalogService 代码声明权限目录
	 * @param roleDelegationPolicy 统一角色权限委派规则
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param roleAuditService 角色白名单审计与提交后日志
	 * @return RolePermissionService业务能力
	 */
	@Bean
	RolePermissionService rolePermissionService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, AuthorizationService authorizationService,
			PermissionCatalogService permissionCatalogService, RoleDelegationPolicy roleDelegationPolicy,
			OidcIdentityProvider oidcIdentityProvider, RoleAuditService roleAuditService) {
		return new DefaultRolePermissionService(roleRepository, rolePermissionRepository, authorizationService,
				permissionCatalogService, roleDelegationPolicy, oidcIdentityProvider, roleAuditService);
	}

	/**
	 * 装配RoleMemberService对应的独立职责。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param subjectRoleRepository 身份角色关联
	 * @param identityMappingRepository 已登记身份查询
	 * @param authorizationService 实时权限门禁及授权写锁
	 * @param roleDelegationPolicy 统一角色权限委派规则
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param roleAuditService 角色白名单审计与提交后日志
	 * @return RoleMemberService业务能力
	 */
	@Bean
	RoleMemberService roleMemberService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, SubjectRoleRepository subjectRoleRepository,
			IdentityMappingRepository identityMappingRepository, AuthorizationService authorizationService,
			RoleDelegationPolicy roleDelegationPolicy, OidcIdentityProvider oidcIdentityProvider,
			RoleAuditService roleAuditService) {
		return new DefaultRoleMemberService(roleRepository, rolePermissionRepository, subjectRoleRepository,
				identityMappingRepository, authorizationService, roleDelegationPolicy, oidcIdentityProvider,
				roleAuditService);
	}

	/**
	 * 装配IdentityDirectoryService对应的独立职责。
	 * @param identityMappingRepository 外部身份映射
	 * @param authorizationService 实时权限门禁及授权写锁
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param authorizationWriteLock 授权变更事务锁与数据库可用性
	 * @return IdentityDirectoryService业务能力
	 */
	@Bean
	IdentityDirectoryService identityDirectoryService(IdentityMappingRepository identityMappingRepository,
			AuthorizationService authorizationService, OidcIdentityProvider oidcIdentityProvider,
			AuthorizationWriteLock authorizationWriteLock) {
		return new IdentityDirectoryService(identityMappingRepository, authorizationService, oidcIdentityProvider,
				authorizationWriteLock);
	}

	/**
	 * 在应用启动时同步可信代码声明，不经用户管理入口执行。
	 * @param permissionCatalogService 代码声明目录及同步服务
	 * @return 启动同步任务
	 */
	@Bean
	ApplicationRunner accessCapabilitySynchronization(PermissionCatalogService permissionCatalogService) {
		return arguments -> permissionCatalogService.synchronizeCapabilities();
	}

	/**
	 * 声明角色管理权限和对应受控页面入口。
	 * @return 代码声明的角色管理能力提供者
	 */
	@Bean
	ModuleCapabilityProvider accessCapabilities() {
		return new ModuleCapabilityProvider() {
			@Override
			public List<PermissionDefinition> permissions() {
				return List.of(new PermissionDefinition(RoleManagementService.MANAGE_PERMISSION, "管理系统角色授权", "access"));
			}

			@Override
			public List<NavigationEntry> entries() {
				return List.of(new NavigationEntry("access.roles", "角色授权", "/access/roles", "User",
						Set.of(RoleManagementService.MANAGE_PERMISSION)));
			}
		};
	}

}
