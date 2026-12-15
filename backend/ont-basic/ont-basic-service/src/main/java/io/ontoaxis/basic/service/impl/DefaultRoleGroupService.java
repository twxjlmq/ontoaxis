package io.ontoaxis.basic.service.impl;

import java.util.List;

import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.RoleGroupDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.impl.IdentityAccessStore;
import io.ontoaxis.basic.service.RoleGroupService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 角色与身份平台直属群组映射的业务实现。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultRoleGroupService implements RoleGroupService {

	private final IdentityAccessStore identityAccessStore;

	private final RoleRepositoryOperations roleRepositoryOperations;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	/**
	 * 注入角色与身份平台直属群组映射的依赖。
	 * @param identityAccessStore 群组关联存储
	 * @param roleRepositoryOperations 角色定义
	 * @param identityPlatformDirectory 身份目录
	 */
	public DefaultRoleGroupService(IdentityAccessStore identityAccessStore,
			RoleRepositoryOperations roleRepositoryOperations, IdentityPlatformDirectory identityPlatformDirectory) {
		this.identityAccessStore = identityAccessStore;
		this.roleRepositoryOperations = roleRepositoryOperations;
		this.identityPlatformDirectory = identityPlatformDirectory;
	}

	@Override
	public List<RoleGroupDTO> findGroups(String roleId) {
		RoleDTO role = this.roleRepositoryOperations.getRoleById(roleId);
		DirectoryDisplayLookup lookup = new DirectoryDisplayLookup(this.identityPlatformDirectory);
		return this.identityAccessStore.findGroups(role.id()).stream().map(lookup::group).toList();
	}

	@Override
	@Transactional
	public void bind(String roleId, String issuer, DirectoryDepartment group, WriteMetadataDTO metadata) {
		RoleDTO role = this.roleRepositoryOperations.getRoleByIdForUpdate(roleId);
		metadata.verifyVersion(role.version());
		if (role.builtin() || !role.enabled())
			throw new BusinessException(400, "INVALID_ROLE", "仅启用的普通角色可绑定群组");
		List<RoleGroupDTO> links = this.identityAccessStore.findGroups(role.id());
		if (links.stream().anyMatch(item -> item.issuer().equals(issuer) && item.groupId().equals(group.id())))
			return;
		if (links.size() >= 100)
			throw new BusinessException(409, "GROUP_LIMIT", "每个角色最多绑定 100 个群组");
		this.identityAccessStore.bind(role, issuer, group, metadata);
	}

	@Override
	@Transactional
	public void unbind(String roleId, String id, WriteMetadataDTO metadata) {
		RoleDTO role = this.roleRepositoryOperations.getRoleByIdForUpdate(roleId);
		metadata.verifyVersion(role.version());
		this.identityAccessStore.unbind(role, id, metadata);
	}

}
