package io.ontoaxis.basic.repository.impl;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.DataChangeMetadataDTO;
import io.ontoaxis.core.repository.jpa.JpaOperations;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.entity.SysSubjectRole;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepository;
import io.ontoaxis.basic.repository.SubjectRoleRepository;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护身份角色关联，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see JpaOperations
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("subjectRoleRepository")
public class JpaSubjectRoleRepository extends JpaOperations<SysSubjectRole, SysSubjectRole.Key>
		implements SubjectRoleRepository {

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaSubjectRoleRepository(RoleRepository roleRepository, RolePermissionRepository rolePermissionRepository) {
		super(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
	}

	@Override
	public boolean isAdministrator(AuthenticatedIdentity identity) {
		return query(
				"select count(s) from SysSubjectRole s join SysRole r on r.id=s.roleId where r.enabled=true and r.code='system_admin' and s.issuer=:issuer and s.subject=:subject",
				Long.class, "issuer", identity.issuer(), "subject", identity.subject())
			.getSingleResult() > 0;
	}

	@Override
	public List<IdentityDTO> findRoleMembers(String roleId) {
		var rows = query(
				"select s.issuer,s.subject,i.username,i.displayName from SysSubjectRole s left join SysIdentity i on i.issuer=s.issuer and i.subject=s.subject where s.roleId=:roleId order by s.issuer,s.subject",
				Object[].class, "roleId", stringIdentifier(roleId))
			.setMaxResults(1001)
			.getResultList();
		if (rows.size() > 1000)
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员超过首期管理上限");
		return rows.stream()
			.map(row -> new IdentityDTO((String) row[0], (String) row[1], row[2] == null ? "" : (String) row[2],
					row[3] == null ? "" : (String) row[3]))
			.toList();
	}

	private boolean insertMember(String roleId, String issuer, String subject) {
		return nativeUpdate(
				"insert into sys_subject_role(role_id,issuer,subject,granted_at) values (:roleId,:issuer,:subject,:grantedAt) on conflict do nothing",
				"roleId", stringIdentifier(roleId), "issuer", issuer, "subject", subject, "grantedAt",
				OffsetDateTime.now()) > 0;
	}

	private boolean deleteMember(String roleId, String issuer, String subject) {
		return update("delete from SysSubjectRole s where s.roleId=:roleId and s.issuer=:issuer and s.subject=:subject",
				"roleId", stringIdentifier(roleId), "issuer", issuer, "subject", subject) > 0;
	}

	@Override
	public Set<String> findEffectiveRoleCodes(String issuer, String subject) {
		if (!hasEntityManager() || issuer == null || subject == null)
			return Set.of();
		return new HashSet<>(query(
				"select r.code from SysRole r join SysSubjectRole s on s.roleId=r.id where r.enabled=true and s.issuer=:issuer and s.subject=:subject",
				String.class, "issuer", issuer, "subject", subject)
			.getResultList());
	}

	@Override
	public boolean insertRoleMember(String roleId, String issuer, String subject) {
		return insertRoleMember(roleId, issuer, subject, null);
	}

	@Override
	public boolean deleteRoleMember(String roleId, String issuer, String subject) {
		return deleteRoleMember(roleId, issuer, subject, null);
	}

	@Override
	public boolean insertRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata) {
		boolean changed = insertMember(roleId, issuer, subject);
		if (changed)
			notifyMember(roleId, issuer, subject, "ROLE_MEMBER_ASSIGNED", metadata == null ? null : metadata.actor());
		return changed;
	}

	@Override
	public boolean deleteRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata) {
		boolean changed = deleteMember(roleId, issuer, subject);
		if (changed)
			notifyMember(roleId, issuer, subject, "ROLE_MEMBER_REVOKED", metadata == null ? null : metadata.actor());
		return changed;
	}

	@Override
	public boolean insertInitialRoleMember(String roleId, String issuer, String subject) {
		boolean changed = insertMember(roleId, issuer, subject);
		if (changed)
			notifyMember(roleId, issuer, subject, "ROLE_ASSIGNED", new AuthenticatedIdentity(issuer, subject, null));
		return changed;
	}

	/**
	 * @param roleId 角色
	 * @param issuer 目标签发者
	 * @param subject 目标主体
	 * @param operation 实际关联动作
	 * @param actor 可信来源
	 */
	private void notifyMember(String roleId, String issuer, String subject, String operation,
			AuthenticatedIdentity actor) {
		var role = this.roleRepository.getRoleById(roleId);
		notifyChange(null, role, new DataChangeMetadataDTO("ROLE", roleId, operation, actor,
				new AuthenticatedIdentity(issuer, subject, null), role.version(),
				Map.of("permissionCodes", List.copyOf(this.rolePermissionRepository.findRolePermissionCodes(roleId)))));
	}

}
