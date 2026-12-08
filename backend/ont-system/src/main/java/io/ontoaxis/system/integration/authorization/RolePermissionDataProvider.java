package io.ontoaxis.system.integration.authorization;

import java.util.HashSet;
import java.util.Set;

import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.dto.PermissionResourceDTO;
import io.ontoaxis.platform.security.authorization.PermissionResourceDataProvider;
import io.ontoaxis.system.model.RoleModel;
import io.ontoaxis.system.repository.PermissionRepository;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.service.PermissionCatalogService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 只读提供角色版本、内置状态及有效权限关联；不编造配置记录的所属人或部门。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class RolePermissionDataProvider implements PermissionResourceDataProvider {

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final PermissionRepository permissionRepository;

	private final PermissionCatalogService permissionCatalogService;

	/**
	 * 装配角色及能力事实来源。
	 * @param roleRepository 角色定义
	 * @param rolePermissionRepository 权限关联
	 * @param permissionRepository 权限启用状态
	 * @param permissionCatalogService 当前实现能力目录
	 */
	public RolePermissionDataProvider(RoleRepository roleRepository, RolePermissionRepository rolePermissionRepository,
			PermissionRepository permissionRepository, PermissionCatalogService permissionCatalogService) {
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.permissionRepository = permissionRepository;
		this.permissionCatalogService = permissionCatalogService;
	}

	@Override
	public Set<String> resourceTypes() {
		return Set.of("system:role");
	}

	@Override
	@Transactional(readOnly = true)
	public PermissionResourceDTO getResource(String resourceId) {
		RoleModel role = this.roleRepository.getRoleById(resourceId);
		Set<String> codes = new HashSet<>(this.permissionRepository
			.findEnabledPermissionCodes(this.rolePermissionRepository.findRolePermissionCodes(resourceId)));
		codes.retainAll(
				this.permissionCatalogService.findDefinitions().stream().map(PermissionDefinition::code).toList());
		return new PermissionResourceDTO(role.id(), role.version(), null, null, null, role.builtin(), codes, false);
	}

}
