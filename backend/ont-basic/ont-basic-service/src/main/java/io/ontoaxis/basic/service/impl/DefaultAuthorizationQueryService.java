package io.ontoaxis.basic.service.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.RoleGrantDTO;
import io.ontoaxis.basic.repository.PermissionRepository;
import io.ontoaxis.basic.repository.RoleDataScopeRepository;
import io.ontoaxis.basic.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.service.AuthorizationQueryService;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.MachineRoleDTO;
import io.ontoaxis.core.dto.PermissionResourceDTO;
import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.policy.DataScopeMode;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 读取角色资源事实及完整授权配置快照；只读事务归属于服务用例，不执行请求授权判定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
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
	public EffectiveAuthorizationDTO loadAuthorization(AuthenticatedIdentity identity, Set<String> groupIds) {
		List<RoleGrantDTO> roleGrants = this.subjectRoleRepository.findGrants(identity.issuer(), identity.subject(),
				groupIds);
		Set<String> roleIds = roleGrants.stream().map(RoleGrantDTO::roleId).collect(Collectors.toSet());
		return snapshot(identity, roleIds, roleGrants.stream().map(RoleGrantDTO::code).collect(Collectors.toSet()));
	}

	@Override
	@Transactional(readOnly = true)
	public List<MachineRoleDTO> findMachineRoles(Set<String> permissions) {
		return this.rolePermissionRepository.findMachineRoles(permissions);
	}

	@Override
	@Transactional(readOnly = true)
	public EffectiveAuthorizationDTO loadMachineAuthorization(AuthenticatedIdentity identity, String roleId) {
		RoleDTO role = this.roleRepository.getRoleById(roleId);
		if (!role.enabled() || role.builtin())
			throw new BusinessException(403, "INVALID_MACHINE_ROLE", "接入应用只能使用已启用的普通角色");
		return snapshot(identity, Set.of(role.id()), Set.of(role.code()));
	}

	/**
	 * 个人与机器共用同一权限目录、数据范围及目标读取规则。
	 * @param identity 已核验身份
	 * @param roleIds 有效角色标识
	 * @param roleCodes 有效角色编码
	 * @return 请求授权快照
	 */
	private EffectiveAuthorizationDTO snapshot(AuthenticatedIdentity identity, Set<String> roleIds,
			Set<String> roleCodes) {
		Set<String> permissions = new HashSet<>(this.rolePermissionRepository.findEffectivePermissionCodes(roleIds));
		permissions.retainAll(this.permissionCatalogService.findDeclaredCodes());
		Map<String, List<RoleDataScopeDTO>> scopes = this.roleDataScopeRepository.findEffectiveScopes(identity, roleIds,
				permissions);
		Map<String, RoleDataScopeTargetsDTO> targets = new HashMap<>();
		for (List<RoleDataScopeDTO> grants : scopes.values()) {
			for (RoleDataScopeDTO grant : grants) {
				if (grant.mode() == DataScopeMode.CUSTOM) {
					targets.computeIfAbsent(grant.roleId(), this.roleDataScopeTargetRepository::findTargets);
				}
			}
		}
		return new EffectiveAuthorizationDTO(identity, roleCodes, permissions, scopes, targets);
	}

	@Override
	@Transactional(readOnly = true)
	public PermissionResourceDTO getRoleResource(String resourceId) {
		RoleDTO role = this.roleRepository.getRoleById(resourceId);
		List<String> assigned = this.rolePermissionRepository.findRolePermissionCodes(resourceId);
		List<String> enabled = this.permissionRepository.findEnabledPermissionCodes(assigned);
		Set<String> codes = new HashSet<>(enabled);
		codes.retainAll(this.permissionCatalogService.findDeclaredCodes());
		return new PermissionResourceDTO(role.id(), role.version(), null, null, role.builtin(), codes, false);
	}

}
