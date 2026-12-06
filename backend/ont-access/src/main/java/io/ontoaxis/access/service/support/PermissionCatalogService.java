package io.ontoaxis.access.service.support;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.access.repository.AuthorizationWriteLock;
import io.ontoaxis.access.repository.PermissionRepository;
import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.access.repository.RoleRepository;
import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.PermissionDefinition;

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
public class PermissionCatalogService {

	private final PermissionRepository permissionRepository;

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final AuthorizationWriteLock authorizationWriteLock;

	private final Optional<CapabilityRegistry> capabilityRegistry;

	/**
	 * 装配此服务的明确协作者。
	 * @param permissionRepository 权限目录持久化
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param authorizationWriteLock 授权变更事务锁与数据库可用性
	 * @param capabilityRegistry 可信模块能力声明
	 */
	public PermissionCatalogService(PermissionRepository permissionRepository, RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, AuthorizationWriteLock authorizationWriteLock,
			Optional<CapabilityRegistry> capabilityRegistry) {
		this.permissionRepository = permissionRepository;
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.authorizationWriteLock = authorizationWriteLock;
		this.capabilityRegistry = capabilityRegistry;
	}

	/**
	 * 读取代码注册的可信权限声明。
	 * @return 模块代码声明的可信权限定义，未装配目录时为空集合
	 */
	public List<PermissionDefinition> findDefinitions() {
		return this.capabilityRegistry.map(CapabilityRegistry::permissions).orElse(List.of());
	}

	/**
	 * 启动时同步代码声明的权限，不属于用户管理入口。
	 */
	@Transactional
	public void synchronizeCapabilities() {
		if (this.authorizationWriteLock.hasDataSource()) {
			this.authorizationWriteLock.acquireAuthorizationWriteLock();
			this.permissionRepository.synchronizePermissionDefinitions(findDefinitions());
			this.rolePermissionRepository.grantPermissions(
					this.roleRepository.findRoleByCode("system_admin").orElseThrow().id(),
					new HashSet<>(findDefinitions().stream().map(PermissionDefinition::code).toList()));
		}
	}

}
