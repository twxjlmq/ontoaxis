package io.ontoaxis.basic.repository.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.RoleDataScopeSnapshotDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysRoleDataScope;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.RoleDataScopeRepository;
import io.ontoaxis.basic.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.event.DataChangeEvent.ChangeType;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.policy.DataScopeMode;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色数据范围，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("roleDataScopeRepository")
public class JpaRoleDataScopeRepository implements RoleDataScopeRepository {

	// 限制单次查询的最坏结果规模，同时保留每个权限独立的角色上限。
	private static final int PERMISSIONS_PER_BATCH = 32;

	private static final int MAX_ROLES_PER_PERMISSION = 500;

	private final Optional<EntityManager> entityManager;

	private final RoleDataScopeTargetRepository roleDataScopeTargetRepository;

	private final ApplicationEventPublisher eventPublisher;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 * @param roleDataScopeTargetRepository 角色数据范围目标仓储
	 * @param eventPublisher 实体变更及审计事件发布器
	 */
	public JpaRoleDataScopeRepository(Optional<EntityManager> entityManager,
			RoleDataScopeTargetRepository roleDataScopeTargetRepository, ApplicationEventPublisher eventPublisher) {
		this.entityManager = entityManager;
		this.roleDataScopeTargetRepository = roleDataScopeTargetRepository;
		this.eventPublisher = eventPublisher;
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(503, "DATABASE_REQUIRED", "数据权限需要业务数据库"));
	}

	@Override
	public Optional<RoleDataScopeSnapshotDTO> findByRoleId(String roleId) {
		return requireEntityManager()
			.createQuery("select s from SysRoleDataScope s where s.roleId=:roleId", SysRoleDataScope.class)
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.getResultList()
			.stream()
			.findFirst()
			.map(row -> new RoleDataScopeSnapshotDTO(
					new RoleDataScopeDTO(roleId, row.getIssuer(), DataScopeMode.valueOf(row.getMode()),
							row.getVersion()),
					this.roleDataScopeTargetRepository.findTargets(roleId), RecordAuditDTO.from(row)));
	}

	/**
	 * 首次写入使用唯一约束，后续更新按版本比较。
	 * @param scope 新范围
	 * @param expectedVersion 更新前版本，首次写入为零
	 * @param actor 可信操作人
	 */
	private void saveRoleDataScope(RoleDataScopeDTO scope, long expectedVersion, AuthenticatedIdentity actor) {
		EntityManager manager = requireEntityManager();
		manager.flush();
		int changed;
		if (expectedVersion == 0) {
			changed = manager.createNativeQuery("""
					insert into sys_role_data_scope(role_id,issuer,mode,version,
					    creator_id,creator,updater_id,updater,update_time)
					values (:roleId,:issuer,:mode,1,:actorId,:actorName,:actorId,:actorName,localtimestamp)
					on conflict do nothing
					""")
				.setParameter("roleId", UuidIdentifier.normalize(scope.roleId()))
				.setParameter("issuer", scope.issuer())
				.setParameter("mode", scope.mode().name())
				.setParameter("actorId", RecordAuditUtils.actorId(actor))
				.setParameter("actorName", actor.recordName())
				.executeUpdate();
		}
		else {
			changed = manager.createQuery("""
					update SysRoleDataScope s
					set s.issuer=:issuer,s.mode=:mode,s.version=s.version+1,
					    s.updaterId=:actorId, s.updater=:actorName, s.updateTime=local datetime
					where s.roleId=:roleId and s.version=:version
					""")
				.setParameter("issuer", scope.issuer())
				.setParameter("mode", scope.mode().name())
				.setParameter("actorId", RecordAuditUtils.actorId(actor))
				.setParameter("actorName", actor.recordName())
				.setParameter("roleId", UuidIdentifier.normalize(scope.roleId()))
				.setParameter("version", expectedVersion)
				.executeUpdate();
		}
		manager.clear();
		if (changed != 1)
			throw new BusinessException(409, "VERSION_CONFLICT", "数据权限已被修改，请刷新后重试");
	}

	@Override
	public Map<String, List<RoleDataScopeDTO>> findEffectiveScopes(AuthenticatedIdentity identity, Set<String> roleIds,
			Set<String> permissionCodes) {
		Map<String, List<RoleDataScopeDTO>> scopes = new HashMap<>();
		List<String> codes = List.copyOf(permissionCodes);
		for (String code : codes) {
			scopes.put(code, new ArrayList<>());
		}
		for (int start = 0; start < codes.size(); start += PERMISSIONS_PER_BATCH) {
			List<String> batch = codes.subList(start, Math.min(start + PERMISSIONS_PER_BATCH, codes.size()));
			var rows = requireEntityManager().createQuery("""
					select p.code as permissionCode, r.id as roleId, r.code as roleCode,
						d.issuer as issuer, d.mode as scopeMode, d.version as scopeVersion
					from SysRole r
					join SysRolePermission rp on rp.roleId = r.id
					join SysPermission p on p.id = rp.permissionId
					left join SysRoleDataScope d on d.roleId = r.id
					where r.id in :roleIds
						and r.enabled = true and p.enabled = true and p.code in :codes
					""", Tuple.class)
				.setParameter("roleIds", roleIds)
				.setParameter("codes", batch)
				.setMaxResults(batch.size() * MAX_ROLES_PER_PERMISSION + 1)
				.getResultList();
			for (Tuple row : rows) {
				List<RoleDataScopeDTO> grants = scopes.get(row.get("permissionCode", String.class));
				if (grants.size() >= MAX_ROLES_PER_PERMISSION) {
					throw new BusinessException(503, "DATA_SCOPE_LIMIT", "有效角色数量超出数据权限计算上限");
				}
				String mode = row.get("scopeMode", String.class);
				DataScopeMode defaultMode = "system_admin".equals(row.get("roleCode")) ? DataScopeMode.ALL
						: DataScopeMode.SELF;
				grants.add(new RoleDataScopeDTO(row.get("roleId", String.class),
						row.get("issuer") == null ? identity.issuer() : row.get("issuer", String.class),
						mode == null ? defaultMode : DataScopeMode.valueOf(mode),
						row.get("scopeVersion") == null ? 0L : row.get("scopeVersion", Long.class)));
			}
		}
		return scopes;
	}

	@Override
	public RoleDataScopeSnapshotDTO saveConfiguration(RoleDataScopeDTO scope, RoleDataScopeTargetsDTO targets,
			long version, WriteMetadataDTO metadata) {
		var existing = findByRoleId(scope.roleId());
		RoleDataScopeSnapshotDTO before = existing.orElseGet(() -> new RoleDataScopeSnapshotDTO(
				new RoleDataScopeDTO(scope.roleId(), scope.issuer(), DataScopeMode.SELF, 0),
				new RoleDataScopeTargetsDTO(List.of(), List.of()), null));
		if (before.scope().version() != version) {
			throw new BusinessException(409, "VERSION_CONFLICT", "数据权限已被修改，请刷新后重试");
		}
		saveRoleDataScope(scope, version, metadata.actor());
		this.roleDataScopeTargetRepository.replaceTargets(scope.roleId(), targets, metadata);
		var changeType = existing.isEmpty() ? ChangeType.CREATE : ChangeType.UPDATE;
		var entity = requireEntityManager()
			.createQuery("select s from SysRoleDataScope s where s.roleId=:roleId", SysRoleDataScope.class)
			.setParameter("roleId", UuidIdentifier.normalize(scope.roleId()))
			.getSingleResult();
		RoleDataScopeSnapshotDTO after = new RoleDataScopeSnapshotDTO(scope, targets, RecordAuditDTO.from(entity));
		this.eventPublisher.publishEvent(DataChangeEvent.of(entity, changeType));
		SystemAuditEvents.publish(this.eventPublisher, SysRoleDataScope.class, before, after,
				new DataChangeMetadataDTO("ROLE_DATA_SCOPE", scope.roleId(), "ROLE_DATA_SCOPE_UPDATED",
						metadata.actor(), null, scope.version(), Map.of()));
		return after;
	}

}
