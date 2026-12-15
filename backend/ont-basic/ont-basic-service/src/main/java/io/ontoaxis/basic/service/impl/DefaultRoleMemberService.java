package io.ontoaxis.basic.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryLookupBudget;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;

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

	private final RoleRepositoryOperations roleRepositoryOperations;

	private final SubjectRoleRepository subjectRoleRepository;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final RoleMemberWriter roleMemberWriter;

	/**
	 * 装配此服务的明确协作者。
	 * @param roleRepositoryOperations 角色定义持久化
	 * @param subjectRoleRepository 身份角色关联
	 * @param identityPlatformDirectory 身份平台只读目录
	 * @param roleMemberWriter 已核验身份与成员关联的事务写入
	 */
	public DefaultRoleMemberService(RoleRepositoryOperations roleRepositoryOperations,
			SubjectRoleRepository subjectRoleRepository, IdentityPlatformDirectory identityPlatformDirectory,
			RoleMemberWriter roleMemberWriter) {
		this.roleRepositoryOperations = roleRepositoryOperations;
		this.subjectRoleRepository = subjectRoleRepository;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.roleMemberWriter = roleMemberWriter;
	}

	/**
	 * 执行成员清单查询用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 目标角色成员的外部身份显示列表
	 */
	@Override
	public List<IdentityDTO> findRoleMembers(String roleId) {
		this.roleRepositoryOperations.getRoleById(roleId);
		List<IdentityDTO> members = this.subjectRoleRepository.findRoleMembers(roleId);
		DirectoryDisplayLookup display = new DirectoryDisplayLookup(this.identityPlatformDirectory);
		return members.stream().map(display::member).toList();
	}

	/**
	 * 共用一次目录时间预算，在写事务前核实全部账号。统一写入顺序，避免并发分配时交叉锁定身份。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份签发者
	 * @param subjects 目标稳定主体列表
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色
	 */
	@Override
	public RoleDTO assignRoleMembers(String roleId, String issuer, List<String> subjects, WriteMetadataDTO metadata) {
		if (subjects == null || subjects.isEmpty() || subjects.size() > 100) {
			throw new BusinessException(400, "INVALID_INPUT", "每次请选择 1 到 100 名用户");
		}
		subjects.forEach(subject -> validateMemberIdentity(issuer, subject));
		DirectoryLookupBudget budget = new DirectoryLookupBudget();
		if (!issuer.equals(this.identityPlatformDirectory.issuer())) {
			throw new BusinessException(400, "INVALID_INPUT", "所选用户与当前身份源不一致");
		}
		List<AuthenticatedIdentity> identities = new ArrayList<>();
		for (String subject : new TreeSet<>(subjects)) {
			budget.check();
			DirectoryUser user = this.identityPlatformDirectory.getUser(subject);
			budget.check();
			if (!subject.equals(user.id()) || !user.enabled()) {
				throw new BusinessException(400, "INVALID_INPUT", "请选择身份平台中已启用的用户");
			}
			identities.add(new AuthenticatedIdentity(issuer, user.id(), user.username(), user.displayName()));
		}
		return this.roleMemberWriter.assign(roleId, identities, metadata);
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
		RoleDTO role = this.roleRepositoryOperations.getRoleByIdForUpdate(roleId);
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
