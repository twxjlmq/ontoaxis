package io.ontoaxis.basic.service.impl;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在完成目录核验后，原子写入身份展示缓存及角色成员关联。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
class RoleMemberWriter {

	private final RoleRepositoryOperations roleRepositoryOperations;

	private final SubjectRoleRepository subjectRoleRepository;

	private final IdentityDirectoryService identityDirectoryService;

	private final RoleService roleService;

	/**
	 * 创建成员分配事务服务。
	 * @param roleRepositoryOperations 角色定义
	 * @param subjectRoleRepository 成员关联
	 * @param roleService 身份访问状态
	 * @param identityDirectoryService 可信身份显示缓存
	 */
	RoleMemberWriter(RoleRepositoryOperations roleRepositoryOperations, SubjectRoleRepository subjectRoleRepository,
			IdentityDirectoryService identityDirectoryService, RoleService roleService) {
		this.roleService = roleService;
		this.roleRepositoryOperations = roleRepositoryOperations;
		this.subjectRoleRepository = subjectRoleRepository;
		this.identityDirectoryService = identityDirectoryService;
	}

	/**
	 * 锁定目标角色并复核版本，不在事务中访问外部目录。
	 * @param roleId 角色标识
	 * @param identities 同一签发者下已核验、去重的目标身份
	 * @param metadata 可信审计身份及版本
	 * @return 当前角色
	 */
	@Transactional
	public RoleDTO assign(String roleId, List<AuthenticatedIdentity> identities, WriteMetadataDTO metadata) {
		RoleDTO role = this.roleRepositoryOperations.getRoleByIdForUpdate(roleId);
		metadata.verifyVersion(role.version());
		if (!role.enabled()) {
			throw new BusinessException(400, "INVALID_INPUT", "请选择启用的角色");
		}
		List<IdentityDTO> members = this.subjectRoleRepository.findRoleMembers(role.id());
		String issuer = identities.getFirst().issuer();
		Set<String> existing = members.stream()
			.filter(member -> issuer.equals(member.issuer()))
			.map(IdentityDTO::subject)
			.collect(Collectors.toSet());
		long additions = identities.stream().filter(identity -> !existing.contains(identity.subject())).count();
		if (members.size() + additions > 1000) {
			throw new BusinessException(409, "MEMBER_LIMIT", "分配后角色成员不能超过 1000 人");
		}
		for (AuthenticatedIdentity identity : identities) {
			if ("system_admin".equals(role.code()) && this.roleService.isSuspended(issuer, identity.subject())) {
				throw new BusinessException(409, "ACCESS_SUSPENDED", "请先恢复该用户的本地访问");
			}
			this.identityDirectoryService.syncVerifiedIdentity(identity, metadata.actor());
			if (!existing.contains(identity.subject())) {
				this.subjectRoleRepository.insertRoleMember(role.id(), issuer, identity.subject(), metadata);
			}
		}
		return role;
	}

}
