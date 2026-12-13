package io.ontoaxis.basic.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.capability.CapabilityRegistry;
import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.basic.repository.PermissionRepository;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.basic.service.RolePermissionService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 读取可信代码声明并在启动事务中同步权限定义及内置角色权限。
 * <p>
 * 供启动同步和内部授权规则使用；用户目录查询入口为{@link RolePermissionService#findPermissions()}。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@org.springframework.stereotype.Service
public class DefaultPermissionCatalogService implements PermissionCatalogService {

	private final PermissionRepository permissionRepository;

	private final RoleRepositoryOperations roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final boolean databaseConfigured;

	private final Optional<CapabilityRegistry> capabilityRegistry;

	/**
	 * 装配此服务的明确协作者。
	 * @param permissionRepository 权限目录持久化
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param entityManagerFactory 可缺省的业务实体工厂
	 * @param capabilityRegistry Controller 注解收集的可信权限目录
	 */
	public DefaultPermissionCatalogService(PermissionRepository permissionRepository,
			RoleRepositoryOperations roleRepository, RolePermissionRepository rolePermissionRepository,
			Optional<jakarta.persistence.EntityManagerFactory> entityManagerFactory,
			Optional<CapabilityRegistry> capabilityRegistry) {
		this.permissionRepository = permissionRepository;
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.databaseConfigured = entityManagerFactory.isPresent();
		this.capabilityRegistry = capabilityRegistry;
	}

	/**
	 * 读取代码注册的可信权限声明。
	 * @return 模块代码声明的可信权限定义，未装配目录时为空集合
	 */
	@Override
	public List<PermissionDefinition> findDefinitions() {
		return this.capabilityRegistry.map(CapabilityRegistry::permissions).orElse(List.of());
	}

	/**
	 * 启动时同步代码声明的权限，不属于用户管理入口。
	 */
	@Transactional
	@Override
	public void synchronizeCapabilities() {
		if (this.databaseConfigured) {
			this.permissionRepository.synchronizePermissionDefinitions(findDefinitions());
			this.rolePermissionRepository.grantPermissions(
					this.roleRepository.findRoleByCode("system_admin").orElseThrow().id(),
					new HashSet<>(this.permissionRepository.findEnabledPermissionCodes(
							findDefinitions().stream().map(PermissionDefinition::code).toList())));
		}
	}

}
