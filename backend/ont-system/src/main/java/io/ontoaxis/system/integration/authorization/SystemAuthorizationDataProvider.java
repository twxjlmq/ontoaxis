package io.ontoaxis.system.integration.authorization;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.dto.AuthorizationSnapshotDTO;
import io.ontoaxis.platform.dto.RoleDataScopeDTO;
import io.ontoaxis.platform.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.platform.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.policy.DataScopeMode;
import io.ontoaxis.system.repository.RoleDataScopeRepository;
import io.ontoaxis.system.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.repository.SubjectRoleRepository;
import io.ontoaxis.system.service.PermissionCatalogService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 集中提供系统授权配置快照；执行模块不读取业务仓储，快照读取处于只读事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class SystemAuthorizationDataProvider implements AuthorizationDataProvider {

	private final RolePermissionRepository rolePermissionRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final RoleDataScopeRepository roleDataScopeRepository;

	private final RoleDataScopeTargetRepository roleDataScopeTargetRepository;

	private final PermissionCatalogService permissionCatalogService;

	/** 创建技术授权数据提供端。 */
	public SystemAuthorizationDataProvider(RolePermissionRepository permissions, SubjectRoleRepository subjects,
			RoleDataScopeRepository scopes, RoleDataScopeTargetRepository targets, PermissionCatalogService catalog) {
		this.rolePermissionRepository = permissions;
		this.subjectRoleRepository = subjects;
		this.roleDataScopeRepository = scopes;
		this.roleDataScopeTargetRepository = targets;
		this.permissionCatalogService = catalog;
	}

	@Override
	@Transactional(readOnly = true)
	public AuthorizationSnapshotDTO loadAuthorization(AuthenticatedIdentity identity) {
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
		return new AuthorizationSnapshotDTO(identity,
				this.subjectRoleRepository.findEffectiveRoleCodes(identity.issuer(), identity.subject()), permissions,
				scopes, targets);
	}

}
