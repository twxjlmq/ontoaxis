package io.ontoaxis.basic.service.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.basic.service.AuthorizationQueryService;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.PermissionRepository;
import io.ontoaxis.core.dto.PermissionResourceDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.policy.DataScopeMode;
import io.ontoaxis.basic.repository.RoleDataScopeRepository;
import io.ontoaxis.basic.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.service.PermissionCatalogService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 读取角色资源事实及完整授权配置快照；只读事务归属于服务用例，不执行请求授权判定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@org.springframework.stereotype.Service
public class DefaultAuthorizationQueryService implements AuthorizationQueryService {

	private final RoleRepositoryOperations roleRepository;

	private final PermissionRepository permissionRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final RoleDataScopeRepository roleDataScopeRepository;

	private final RoleDataScopeTargetRepository roleDataScopeTargetRepository;

	private final PermissionCatalogService permissionCatalogService;

	/**
	 * 装配授权配置的只读来源；事务由公开查询方法统一管理。
	 * @param roleRepository 角色定义
	 * @param permissionRepository 已启用权限目录
	 * @param rolePermissionRepository 角色权限关联
	 * @param subjectRoleRepository 身份角色关联
	 * @param roleDataScopeRepository 数据范围配置
	 * @param roleDataScopeTargetRepository 自定义范围目标
	 * @param permissionCatalogService 当前已实现的权限声明
	 */
	public DefaultAuthorizationQueryService(RoleRepositoryOperations roleRepository,
			PermissionRepository permissionRepository, RolePermissionRepository rolePermissionRepository,
			SubjectRoleRepository subjectRoleRepository, RoleDataScopeRepository roleDataScopeRepository,
			RoleDataScopeTargetRepository roleDataScopeTargetRepository,
			PermissionCatalogService permissionCatalogService) {
		this.roleRepository = roleRepository;
		this.permissionRepository = permissionRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.subjectRoleRepository = subjectRoleRepository;
		this.roleDataScopeRepository = roleDataScopeRepository;
		this.roleDataScopeTargetRepository = roleDataScopeTargetRepository;
		this.permissionCatalogService = permissionCatalogService;
	}

	@Override
	@Transactional(readOnly = true)
	public EffectiveAuthorizationDTO loadAuthorization(AuthenticatedIdentity identity) {
		Set<String> permissions = new HashSet<>(this.rolePermissionRepository.findEffectivePermissionCodes(identity));
		permissions.retainAll(
				this.permissionCatalogService.findDefinitions().stream().map(PermissionDefinition::code).toList());
		Map<String, List<RoleDataScopeDTO>> scopes = new HashMap<>();
		Map<String, RoleDataScopeTargetsDTO> targets = new HashMap<>();
		for (String permission : permissions) {
			List<RoleDataScopeDTO> grants = this.roleDataScopeRepository.findEffectiveScopes(identity, permission);
			scopes.put(permission, grants);
			for (RoleDataScopeDTO grant : grants) {
				if (grant.mode() == DataScopeMode.CUSTOM) {
					targets.computeIfAbsent(grant.roleId(), this.roleDataScopeTargetRepository::findTargets);
				}
			}
		}
		return new EffectiveAuthorizationDTO(identity,
				this.subjectRoleRepository.findEffectiveRoleCodes(identity.issuer(), identity.subject()), permissions,
				scopes, targets);
	}

	@Override
	@Transactional(readOnly = true)
	public PermissionResourceDTO getRoleResource(String resourceId) {
		RoleDTO role = this.roleRepository.getRoleById(resourceId);
		Set<String> codes = new HashSet<>(this.permissionRepository
			.findEnabledPermissionCodes(this.rolePermissionRepository.findRolePermissionCodes(resourceId)));
		codes.retainAll(
				this.permissionCatalogService.findDefinitions().stream().map(PermissionDefinition::code).toList());
		return new PermissionResourceDTO(role.id(), role.version(), null, null, null, role.builtin(), codes, false);
	}

}
