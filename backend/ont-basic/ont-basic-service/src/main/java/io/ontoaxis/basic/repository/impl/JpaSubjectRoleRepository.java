package io.ontoaxis.basic.repository.impl;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysSubjectRole;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.event.DataChangeEvent.ChangeType;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护身份角色关联，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("subjectRoleRepository")
public class JpaSubjectRoleRepository implements SubjectRoleRepository {

	@Autowired
	private ApplicationEventPublisher applicationEventPublisher;

	private Optional<EntityManager> sharedEntityManager = Optional.empty();

	/**
	 * @param factory 应用配置的实体工厂，可缺省
	 */
	@Autowired
	void setEntityManagerFactory(Optional<EntityManagerFactory> factory) {
		this.sharedEntityManager = factory.map(SharedEntityManagerCreator::createSharedEntityManager);
	}

	/**
	 * @return Spring 管理的事务感知实体管理器
	 */
	private EntityManager entityManager() {
		return this.sharedEntityManager
			.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	private final RoleRepositoryOperations roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaSubjectRoleRepository(RoleRepositoryOperations roleRepository,
			RolePermissionRepository rolePermissionRepository) {
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
	}

	@Override
	public boolean isAdministrator(AuthenticatedIdentity identity) {
		return entityManager().createQuery(
				"select count(s) from SysSubjectRole s join SysRole r on r.id=s.roleId where r.enabled=true and r.code='system_admin' and s.issuer=:issuer and s.subject=:subject",
				Long.class)
			.setParameter("issuer", identity.issuer())
			.setParameter("subject", identity.subject())
			.getSingleResult() > 0;
	}

	@Override
	public List<IdentityDTO> findRoleMembers(String roleId) {
		var rows = entityManager().createQuery(
				"select s.issuer,s.subject,i.username,i.displayName from SysSubjectRole s left join SysIdentity i on i.issuer=s.issuer and i.subject=s.subject where s.roleId=:roleId order by s.issuer,s.subject",
				Object[].class)
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.setMaxResults(1001)
			.getResultList();
		if (rows.size() > 1000)
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员超过首期管理上限");
		return rows.stream()
			.map(row -> new IdentityDTO((String) row[0], (String) row[1], row[2] == null ? "" : (String) row[2],
					row[3] == null ? "" : (String) row[3]))
			.toList();
	}

	/**
	 * @param member 待写入的成员关联主键
	 * @return 新建关联，已存在时为空
	 */
	private Optional<SysSubjectRole> insertMember(SysSubjectRole.Key member) {
		entityManager().flush();
		var inserted = entityManager().createNativeQuery(
				"insert into sys_subject_role(role_id,issuer,subject,granted_at) values (:roleId,:issuer,:subject,:grantedAt) on conflict do nothing returning *",
				SysSubjectRole.class)
			.setParameter("roleId", member.roleId())
			.setParameter("issuer", member.issuer())
			.setParameter("subject", member.subject())
			.setParameter("grantedAt", OffsetDateTime.now())
			.getResultList();
		entityManager().clear();
		return inserted.stream().findFirst().map(SysSubjectRole.class::cast);
	}

	/**
	 * @param member 待删除的成员关联主键
	 * @return 实际删除的关联，不存在时为空
	 */
	private Optional<SysSubjectRole> deleteMember(SysSubjectRole.Key member) {
		entityManager().flush();
		var deleted = entityManager().createNativeQuery(
				"delete from sys_subject_role where role_id=:roleId and issuer=:issuer and subject=:subject returning *",
				SysSubjectRole.class)
			.setParameter("roleId", member.roleId())
			.setParameter("issuer", member.issuer())
			.setParameter("subject", member.subject())
			.getResultList();
		entityManager().clear();
		return deleted.stream().findFirst().map(SysSubjectRole.class::cast);
	}

	@Override
	public Set<String> findEffectiveRoleCodes(String issuer, String subject) {
		if (this.sharedEntityManager.isEmpty() || issuer == null || subject == null)
			return Set.of();
		return new HashSet<>(entityManager().createQuery(
				"select r.code from SysRole r join SysSubjectRole s on s.roleId=r.id where r.enabled=true and s.issuer=:issuer and s.subject=:subject",
				String.class)
			.setParameter("issuer", issuer)
			.setParameter("subject", subject)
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
		var changed = insertMember(new SysSubjectRole.Key(issuer, subject, UuidIdentifier.normalize(roleId)));
		changed.ifPresent(member -> notifyMember(member, ChangeType.CREATE, "ROLE_MEMBER_ASSIGNED",
				metadata == null ? null : metadata.actor()));
		return changed.isPresent();
	}

	@Override
	public boolean deleteRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata) {
		var changed = deleteMember(new SysSubjectRole.Key(issuer, subject, UuidIdentifier.normalize(roleId)));
		changed.ifPresent(member -> notifyMember(member, ChangeType.DELETE, "ROLE_MEMBER_REVOKED",
				metadata == null ? null : metadata.actor()));
		return changed.isPresent();
	}

	@Override
	public boolean insertInitialRoleMember(String roleId, String issuer, String subject) {
		var changed = insertMember(new SysSubjectRole.Key(issuer, subject, UuidIdentifier.normalize(roleId)));
		changed.ifPresent(member -> notifyMember(member, ChangeType.CREATE, "ROLE_ASSIGNED",
				new AuthenticatedIdentity(issuer, subject, null)));
		return changed.isPresent();
	}

	/**
	 * @param member 实际新增或删除的成员关联
	 * @param changeType 关联实际增删类型
	 * @param operation 业务授权动作
	 * @param actor 可信来源
	 */
	private void notifyMember(SysSubjectRole member, ChangeType changeType, String operation,
			AuthenticatedIdentity actor) {
		String roleId = member.getRoleId();
		var role = this.roleRepository.getRoleById(roleId);
		var target = new AuthenticatedIdentity(member.getIssuer(), member.getSubject(), null);
		this.applicationEventPublisher.publishEvent(DataChangeEvent.of(member, changeType));
		SystemAuditEvents.publish(this.applicationEventPublisher, SysSubjectRole.class, null, role,
				new DataChangeMetadataDTO("ROLE", roleId, operation, actor, target, role.version(),
						Map.of("permissionCodes",
								List.copyOf(this.rolePermissionRepository.findRolePermissionCodes(roleId)))));
	}

}
