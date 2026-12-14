package io.ontoaxis.basic.service.impl;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 只查询、分配和撤销角色成员；针对目标角色维护并发约束且不推进角色版本。
 * <p>
 * 成员变更保留幂等及最后一名管理员约束，提交后发布业务变更。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultRoleMemberService implements RoleMemberService {

	private final RoleRepositoryOperations roleRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final Optional<IdentityMappingRepository> identityMappingRepository;

	/**
	 * 装配此服务的明确协作者。
	 * @param roleRepository 角色定义持久化
	 * @param subjectRoleRepository 身份角色关联
	 * @param identityMappingRepository 已登记身份查询
	 */
	public DefaultRoleMemberService(RoleRepositoryOperations roleRepository,
			SubjectRoleRepository subjectRoleRepository,
			Optional<IdentityMappingRepository> identityMappingRepository) {
		this.roleRepository = roleRepository;
		this.subjectRoleRepository = subjectRoleRepository;
		this.identityMappingRepository = identityMappingRepository;
	}

	/**
	 * 执行成员清单查询用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 目标角色成员的外部身份显示列表
	 */
	@Override
	public List<IdentityDTO> findRoleMembers(String roleId) {
		this.roleRepository.getRoleById(roleId);
		return this.subjectRoleRepository.findRoleMembers(roleId);
	}

	/**
	 * 分配角色成员，重复关联不发布变更。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份签发者
	 * @param subject 目标稳定主体
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色
	 */
	@Override
	@Transactional
	public RoleDTO assignRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata) {
		RoleDTO role = this.roleRepository.getRoleByIdForUpdate(roleId);
		metadata.verifyVersion(role.version());
		validateMemberIdentity(issuer, subject);
		List<IdentityDTO> members = this.subjectRoleRepository.findRoleMembers(role.id());
		if (members.size() >= 1000 && members.stream()
			.noneMatch(member -> member.issuer().equals(issuer) && member.subject().equals(subject))) {
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员达到首期上限");
		}
		if (!role.enabled() || !this.identityMappingRepository
			.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"))
			.existsByIssuerAndSubject(issuer, subject)) {
			throw new BusinessException(400, "INVALID_INPUT", "请选择可信的已登记身份及启用角色");
		}
		this.subjectRoleRepository.insertRoleMember(role.id(), issuer, subject, metadata);
		return role;
	}

	/**
	 * 撤销角色成员，保护最后一名管理员。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份签发者
	 * @param subject 目标稳定主体
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色
	 */
	@Override
	@Transactional
	public RoleDTO revokeRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata) {
		RoleDTO role = this.roleRepository.getRoleByIdForUpdate(roleId);
		metadata.verifyVersion(role.version());
		validateMemberIdentity(issuer, subject);
		if ("system_admin".equals(role.code())) {
			List<IdentityDTO> members = this.subjectRoleRepository.findRoleMembers(role.id());
			if (members.size() == 1 && members.getFirst().issuer().equals(issuer)
					&& members.getFirst().subject().equals(subject)) {
				throw new BusinessException(409, "LAST_ADMINISTRATOR", "不能撤销最后一位管理员");
			}
		}
		this.subjectRoleRepository.deleteRoleMember(role.id(), issuer, subject, metadata);
		return role;
	}

	/**
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份在签发者内的稳定标识
	 */
	private void validateMemberIdentity(String issuer, String subject) {
		if (issuer == null || issuer.length() > 512 || subject == null || subject.isBlank() || subject.length() > 255) {
			throw new BusinessException(400, "INVALID_INPUT", "身份不合法");
		}
	}

}
