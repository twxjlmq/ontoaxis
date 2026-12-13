package io.ontoaxis.basic.repository.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.RoleDataScopeSnapshotDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysRoleDataScope;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.RoleDataScopeRepository;
import io.ontoaxis.basic.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.event.DataChangeEvent.ChangeType;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.policy.DataScopeMode;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色数据范围，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("roleDataScopeRepository")
public class JpaRoleDataScopeRepository implements RoleDataScopeRepository {

	private java.util.Optional<EntityManager> sharedEntityManager = java.util.Optional.empty();

	/**
	 * @param factory 应用配置的实体工厂，可缺省
	 */
	@Autowired
	void setEntityManagerFactory(java.util.Optional<EntityManagerFactory> factory) {
		this.sharedEntityManager = factory.map(SharedEntityManagerCreator::createSharedEntityManager);
	}

	/**
	 * @return Spring 管理的事务感知实体管理器
	 */
	private EntityManager entityManager() {
		return this.sharedEntityManager
			.orElseThrow(() -> new BusinessException(503, "DATABASE_REQUIRED", "数据权限需要业务数据库"));
	}

	private final RoleDataScopeTargetRepository roleDataScopeTargetRepository;

	@Autowired
	private ApplicationEventPublisher applicationEventPublisher;

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaRoleDataScopeRepository(RoleDataScopeTargetRepository roleDataScopeTargetRepository) {
		this.roleDataScopeTargetRepository = roleDataScopeTargetRepository;
	}

	@Override
	public Optional<RoleDataScopeDTO> findByRoleId(String roleId) {
		return entityManager()
			.createQuery("select s from SysRoleDataScope s where s.roleId=:roleId", SysRoleDataScope.class)
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.getResultList()
			.stream()
			.findFirst()
			.map(row -> new RoleDataScopeDTO(roleId, row.getIssuer(), DataScopeMode.valueOf(row.getMode()),
					row.getVersion()));
	}

	@Override
	public void saveRoleDataScope(RoleDataScopeDTO scope, long expectedVersion) {
		int changed;
		if (expectedVersion == 0) {
			entityManager().flush();
			changed = entityManager().createNativeQuery(
					"insert into sys_role_data_scope(role_id,issuer,mode,version) values (:roleId,:issuer,:mode,1) on conflict do nothing")
				.setParameter("roleId", UuidIdentifier.normalize(scope.roleId()))
				.setParameter("issuer", scope.issuer())
				.setParameter("mode", scope.mode().name())
				.executeUpdate();
			entityManager().clear();
		}
		else {
			entityManager().flush();
			changed = entityManager().createQuery(
					"update SysRoleDataScope s set s.issuer=:issuer,s.mode=:mode,s.version=s.version+1 where s.roleId=:roleId and s.version=:version")
				.setParameter("issuer", scope.issuer())
				.setParameter("mode", scope.mode().name())
				.setParameter("roleId", UuidIdentifier.normalize(scope.roleId()))
				.setParameter("version", expectedVersion)
				.executeUpdate();
			entityManager().clear();
		}
		if (changed != 1)
			throw new BusinessException(409, "VERSION_CONFLICT", "数据权限已被修改，请刷新后重试");
	}

	@Override
	public List<RoleDataScopeDTO> findEffectiveScopes(AuthenticatedIdentity identity, String permissionCode) {
		var rows = entityManager().createQuery(
				"select r.id,r.code,d.issuer,d.mode,d.version from SysSubjectRole s join SysRole r on r.id=s.roleId join SysRolePermission rp on rp.roleId=r.id join SysPermission p on p.id=rp.permissionId left join SysRoleDataScope d on d.roleId=r.id where s.issuer=:issuer and s.subject=:subject and r.enabled=true and p.enabled=true and p.code=:permission",
				Object[].class)
			.setParameter("issuer", identity.issuer())
			.setParameter("subject", identity.subject())
			.setParameter("permission", permissionCode)
			.setMaxResults(501)
			.getResultList();
		if (rows.size() > 500)
			throw new BusinessException(503, "DATA_SCOPE_LIMIT", "有效角色数量超出数据权限计算上限");
		return rows.stream()
			.map(row -> new RoleDataScopeDTO(row[0].toString(), row[2] == null ? identity.issuer() : (String) row[2],
					row[3] == null ? ("system_admin".equals(row[1]) ? DataScopeMode.ALL : DataScopeMode.SELF)
							: DataScopeMode.valueOf((String) row[3]),
					row[4] == null ? 0 : (Long) row[4]))
			.toList();
	}

	@Override
	public void saveConfiguration(RoleDataScopeDTO scope, RoleDataScopeTargetsDTO targets, long version,
			WriteMetadataDTO metadata) {
		var existing = findByRoleId(scope.roleId());
		var previous = existing.orElse(new RoleDataScopeDTO(scope.roleId(), scope.issuer(), DataScopeMode.SELF, 0));
		var before = new RoleDataScopeSnapshotDTO(previous,
				this.roleDataScopeTargetRepository.findTargets(scope.roleId()));
		saveRoleDataScope(scope, version);
		this.roleDataScopeTargetRepository.replaceTargets(scope.roleId(), targets);
		var after = new RoleDataScopeSnapshotDTO(scope, targets);
		var changeType = existing.isEmpty() ? ChangeType.CREATE : ChangeType.UPDATE;
		var entity = entityManager()
			.createQuery("select s from SysRoleDataScope s where s.roleId=:roleId", SysRoleDataScope.class)
			.setParameter("roleId", UuidIdentifier.normalize(scope.roleId()))
			.getSingleResult();
		this.applicationEventPublisher.publishEvent(DataChangeEvent.of(entity, changeType));
		SystemAuditEvents.publish(this.applicationEventPublisher, SysRoleDataScope.class, before, after,
				new DataChangeMetadataDTO("ROLE_DATA_SCOPE", scope.roleId(), "ROLE_DATA_SCOPE_UPDATED",
						metadata.actor(), null, scope.version(), Map.of()));
	}

}
