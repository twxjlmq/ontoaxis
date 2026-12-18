package io.ontoaxis.basic.repository.impl;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.EntityManager;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.RoleGrantDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysSubjectRole;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.event.DataChangeEvent.ChangeType;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护身份角色关联，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("subjectRoleRepository")
public class JpaSubjectRoleRepository implements SubjectRoleRepository {

	private final Optional<EntityManager> entityManager;

	private final ApplicationEventPublisher eventPublisher;

	private final RoleRepositoryOperations roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 * @param eventPublisher 实体变更及审计事件发布器
	 * @param roleRepository 角色定义仓储
	 * @param rolePermissionRepository 角色权限关联仓储
	 */
	public JpaSubjectRoleRepository(Optional<EntityManager> entityManager, ApplicationEventPublisher eventPublisher,
			RoleRepositoryOperations roleRepository, RolePermissionRepository rolePermissionRepository) {
		this.entityManager = entityManager;
		this.eventPublisher = eventPublisher;
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public boolean isAdministrator(AuthenticatedIdentity identity) {
		return requireEntityManager().createQuery(
				"select count(s) from SysSubjectRole s join SysRole r on r.id=s.roleId where r.enabled=true and r.code='system_admin' and s.issuer=:issuer and s.subject=:subject",
				Long.class)
			.setParameter("issuer", identity.issuer())
			.setParameter("subject", identity.subject())
			.getSingleResult() > 0;
	}

	@Override
	public List<IdentityDTO> findRoleMembers(String roleId) {
		var rows = requireEntityManager().createQuery("""
				select s.issuer,s.subject,i.username,i.displayName,s.creator,s.grantedAt,s.creatorId
				from SysSubjectRole s
				left join SysIdentity i
				on i.issuer=s.issuer and i.subject=s.subject
				where s.roleId=:roleId order by s.issuer,s.subject
				""", Object[].class)
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.setMaxResults(1001)
			.getResultList();
		if (rows.size() > 1000)
			throw new BusinessException(409, "MEMBER_LIMIT", "角色成员超过首期管理上限");
		return rows.stream()
			.map(row -> new IdentityDTO((String) row[0], (String) row[1], row[2] == null ? "" : (String) row[2],
					row[3] == null ? "" : (String) row[3],
					new RecordAuditDTO((String) row[6], (String) row[4], ((OffsetDateTime) row[5]).toInstant(), null,
							null, null)))
			.toList();
	}

	/**
	 * @param member 待写入的成员关联主键
	 * @param actor 授权操作人，初始化时为空
	 * @return 新建关联，已存在时为空
	 */
	private Optional<SysSubjectRole> insertMember(SysSubjectRole.Key member, AuthenticatedIdentity actor) {
		requireEntityManager().flush();
		var inserted = requireEntityManager().createNativeQuery("""
				insert into sys_subject_role(role_id,issuer,subject,granted_at,creator,creator_id)
				values (:roleId,:issuer,:subject,:grantedAt,:creator,:creatorId)
				on conflict do nothing
				returning *
				""", SysSubjectRole.class)
			.setParameter("roleId", member.roleId())
			.setParameter("issuer", member.issuer())
			.setParameter("subject", member.subject())
			.setParameter("grantedAt", OffsetDateTime.now())
			.setParameter("creator", actor == null ? null : actor.recordName())
			.setParameter("creatorId", RecordAuditUtils.actorId(actor))
			.getResultList();
		requireEntityManager().clear();
		return inserted.stream().findFirst().map(SysSubjectRole.class::cast);
	}

	/**
	 * @param member 待删除的成员关联主键
	 * @return 实际删除的关联，不存在时为空
	 */
	private Optional<SysSubjectRole> deleteMember(SysSubjectRole.Key member) {
		requireEntityManager().flush();
		var deleted = requireEntityManager().createNativeQuery(
				"delete from sys_subject_role where role_id=:roleId and issuer=:issuer and subject=:subject returning *",
				SysSubjectRole.class)
			.setParameter("roleId", member.roleId())
			.setParameter("issuer", member.issuer())
			.setParameter("subject", member.subject())
			.getResultList();
		requireEntityManager().clear();
		return deleted.stream().findFirst().map(SysSubjectRole.class::cast);
	}

	@Override
	public List<RoleGrantDTO> findGrants(String issuer, String subject, Set<String> groupIds) {
		if (this.entityManager.isEmpty() || issuer == null || subject == null)
			return List.of();
		return requireEntityManager()
			.createQuery(
					"""
							select new io.ontoaxis.basic.dto.RoleGrantDTO(r.id, r.code, r.name,
							  case when s.roleId is null then false else true end, g.groupId)
							from SysRole r
							left join SysSubjectRole s on s.roleId=r.id and s.issuer=:issuer and s.subject=:subject
							left join SysRoleGroup g on g.roleId=r.id and r.builtin=false and g.issuer=:issuer and g.groupId in :groups
							where r.enabled=true and (s.roleId is not null or g.id is not null)
							and not exists (select i.id from SysIdentity i where i.issuer=:issuer and i.subject=:subject and i.suspended=true)
							order by r.code, g.groupId
							""",
					RoleGrantDTO.class)
			.setParameter("issuer", issuer)
			.setParameter("subject", subject)
			.setParameter("groups", groupIds)
			.getResultList();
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
		var changed = insertMember(new SysSubjectRole.Key(issuer, subject, UuidIdentifier.normalize(roleId)),
				metadata == null ? null : metadata.actor());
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
		var changed = insertMember(new SysSubjectRole.Key(issuer, subject, UuidIdentifier.normalize(roleId)), null);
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
		this.eventPublisher.publishEvent(DataChangeEvent.of(member, changeType));
		SystemAuditEvents.publish(this.eventPublisher, SysSubjectRole.class, null, role, new DataChangeMetadataDTO(
				"ROLE", roleId, operation, actor, target, role.version(),
				Map.of("permissionCodes", List.copyOf(this.rolePermissionRepository.findRolePermissionCodes(roleId)))));
	}

}
