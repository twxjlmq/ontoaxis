package io.ontoaxis.basic.service.impl;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.service.RoleMemberService;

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
@org.springframework.stereotype.Service
public class DefaultRoleMemberService implements RoleMemberService {

	private final RoleRepositoryOperations roleRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final IdentityMappingRepository identityMappingRepository;

	/**
	 * 装配此服务的明确协作者。
	 * @param roleRepository 角色定义持久化
	 * @param subjectRoleRepository 身份角色关联
	 * @param identityMappingRepository 已登记身份查询
	 */
	public DefaultRoleMemberService(RoleRepositoryOperations roleRepository,
			SubjectRoleRepository subjectRoleRepository, IdentityMappingRepository identityMappingRepository) {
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
		metadata.verifyVersion(this.roleRepository.getRoleByIdForUpdate(roleId).version());
		return changeRoleMember(roleId, issuer, subject, true, metadata);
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
		metadata.verifyVersion(this.roleRepository.getRoleByIdForUpdate(roleId).version());
		return changeRoleMember(roleId, issuer, subject, false, metadata);
	}

	/**
	 * 执行成员分配或撤销用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份在签发者内的稳定标识
	 * @param assign 是否新增成员，否则撤销
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 操作后的角色快照；幂等无变化时返回原角色
	 */
	private RoleDTO changeRoleMember(String roleId, String issuer, String subject, boolean assign,
			WriteMetadataDTO metadata) {
		RoleDTO role = this.roleRepository.getRoleById(roleId);
		if (issuer == null || issuer.length() > 512 || subject == null || subject.isBlank() || subject.length() > 255) {
			invalidInput("身份不合法");
		}

		if (assign && this.subjectRoleRepository.findRoleMembers(roleId).size() >= 1000
				&& this.subjectRoleRepository.findRoleMembers(roleId)
					.stream()
					.noneMatch(i -> i.issuer().equals(issuer) && i.subject().equals(subject))) {
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员达到首期上限");
		}
		if (assign && (!role.enabled() || !this.identityMappingRepository.existsIdentity(issuer, subject))) {
			invalidInput("请选择可信的已登记身份及启用角色");
		}
		if (!assign && role.code().equals("system_admin")) {
			List<IdentityDTO> members = this.subjectRoleRepository.findRoleMembers(roleId);
			if (members.size() <= 1
					&& members.stream().anyMatch(i -> i.issuer().equals(issuer) && i.subject().equals(subject))) {
				throw new BusinessException(409, "LAST_ADMINISTRATOR", "不能撤销最后一位管理员");
			}
		}
		if (assign)
			this.subjectRoleRepository.insertRoleMember(roleId, issuer, subject, metadata);
		else
			this.subjectRoleRepository.deleteRoleMember(roleId, issuer, subject, metadata);
		return this.roleRepository.getRoleById(roleId);
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void invalidInput(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

}
