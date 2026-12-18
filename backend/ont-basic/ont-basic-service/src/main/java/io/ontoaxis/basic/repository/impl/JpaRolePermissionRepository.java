package io.ontoaxis.basic.repository.impl;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.entity.SysRolePermission;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.core.dto.MachineRoleDTO;
import io.ontoaxis.core.event.UpdateEntityEvent;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色权限关联，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("rolePermissionRepository")
public class JpaRolePermissionRepository implements RolePermissionRepository {

	private final Optional<EntityManager> entityManager;

	private final RoleRepositoryOperations roleRepository;

	private final ApplicationEventPublisher eventPublisher;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 * @param roleRepository 角色定义仓储
	 * @param eventPublisher 实体变更及审计事件发布器
	 */
	public JpaRolePermissionRepository(Optional<EntityManager> entityManager, RoleRepositoryOperations roleRepository,
			ApplicationEventPublisher eventPublisher) {
		this.entityManager = entityManager;
		this.roleRepository = roleRepository;
		this.eventPublisher = eventPublisher;
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public Set<String> findEffectivePermissionCodes(Set<String> roleIds) {
		if (roleIds.isEmpty() || this.entityManager.isEmpty())
			return Set.of();
		return new HashSet<>(requireEntityManager().createQuery(
				"select distinct p.code from SysPermission p join SysRolePermission rp on rp.permissionId=p.id join SysRole r on r.id=rp.roleId where p.enabled=true and r.enabled=true and r.id in :roleIds",
				String.class)
			.setParameter("roleIds", roleIds)
			.getResultList());
	}

	@Override
	public List<String> findRolePermissionCodes(String roleId) {
		return requireEntityManager().createQuery(
				"select p.code from SysPermission p join SysRolePermission rp on rp.permissionId=p.id where rp.roleId=:roleId order by p.code",
				String.class)
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.getResultList();
	}

	@Override
	public void replaceRolePermissions(String roleId, Set<String> permissions) {
		requireEntityManager().flush();
		requireEntityManager().createQuery("delete from SysRolePermission rp where rp.roleId=:roleId")
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.executeUpdate();
		requireEntityManager().clear();
		grantPermissions(roleId, permissions);
	}

	@Override
	public void grantPermissions(String roleId, Set<String> permissions) {
		if (permissions.isEmpty())
			return;
		// 初始化及并发增量授权保持幂等，一次SQL绑定整个权限集合，不逐条查询。
		requireEntityManager().flush();
		requireEntityManager().createNativeQuery(
				"insert into sys_role_permission(role_id,permission_id) select :roleId,p.id from sys_permission p where p.code in (:codes) on conflict do nothing")
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.setParameter("codes", permissions)
			.executeUpdate();
		requireEntityManager().clear();
	}

	@Override
	public void revokePermissions(String roleId, Set<String> permissions) {
		if (permissions.isEmpty())
			return;
		requireEntityManager().flush();
		requireEntityManager().createQuery(
				"delete from SysRolePermission rp where rp.roleId=:roleId and rp.permissionId in (select p.id from SysPermission p where p.code in :codes)")
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.setParameter("codes", permissions)
			.executeUpdate();
		requireEntityManager().clear();
	}

	@Override
	public RoleDTO changePermissions(RoleDTO before, List<String> previousCodes, Set<String> granted,
			Set<String> revoked, WriteMetadataDTO metadata) {
		String roleId = before.id();
		grantPermissions(roleId, granted);
		revokePermissions(roleId, revoked);
		this.roleRepository.incrementRoleVersion(roleId, before.version(), metadata);
		RoleDTO after = this.roleRepository.getRoleById(roleId);
		String operation = revoked.isEmpty() ? "ROLE_PERMISSIONS_GRANTED"
				: granted.isEmpty() ? "ROLE_PERMISSIONS_REVOKED" : "ROLE_PERMISSIONS_CHANGED";
		notifyRole(before, after, operation, previousCodes, metadata);
		return after;
	}

	@Override
	public RoleDTO replacePermissionConfiguration(RoleDTO before, Set<String> codes, WriteMetadataDTO metadata) {
		String roleId = before.id();
		List<String> previousCodes = List.copyOf(findRolePermissionCodes(roleId));
		replaceRolePermissions(roleId, codes);
		this.roleRepository.incrementRoleVersion(roleId, before.version(), metadata);
		RoleDTO after = this.roleRepository.getRoleById(roleId);
		notifyRole(before, after, "ROLE_PERMISSIONS_UPDATED", previousCodes, metadata);
		return after;
	}

	/**
	 * @param before 原角色
	 * @param after 新角色
	 * @param operation 业务操作
	 * @param previousCodes 修改前的完整权限快照
	 * @param metadata 可信来源
	 */
	private void notifyRole(RoleDTO before, RoleDTO after, String operation, List<String> previousCodes,
			WriteMetadataDTO metadata) {
		var role = requireEntityManager().find(SysRole.class, after.id());
		this.eventPublisher.publishEvent(new UpdateEntityEvent(role));
		SystemAuditEvents.publish(this.eventPublisher, SysRolePermission.class, before, after,
				new DataChangeMetadataDTO("ROLE", after.id(), operation, metadata.actor(), null, after.version(),
						Map.of("previousPermissionCodes", previousCodes, "permissionCodes",
								List.copyOf(findRolePermissionCodes(after.id())))));
	}

	@Override
	public List<MachineRoleDTO> findMachineRoles(Set<String> permissions) {
		List<Tuple> rows = requireEntityManager().createQuery("""
				select distinct r.id as roleId, r.name as roleName, p.code as permission
				from SysRole r left join SysRolePermission rp on rp.roleId=r.id
				left join SysPermission p on p.id=rp.permissionId and p.enabled=true and p.code in :permissions
				where r.enabled=true and r.builtin=false
				order by r.name,r.id
				""", Tuple.class).setParameter("permissions", permissions).getResultList();
		Map<String, MachineRoleDTO> roles = new LinkedHashMap<>();
		for (Tuple row : rows) {
			String id = row.get("roleId", String.class);
			MachineRoleDTO role = roles.computeIfAbsent(id,
					key -> new MachineRoleDTO(key, row.get("roleName", String.class), new HashSet<>()));
			String code = row.get("permission", String.class);
			if (code != null)
				role.permissions().add(code);
		}
		return roles.values()
			.stream()
			.map(role -> new MachineRoleDTO(role.id(), role.name(), Set.copyOf(role.permissions())))
			.toList();
	}

}
