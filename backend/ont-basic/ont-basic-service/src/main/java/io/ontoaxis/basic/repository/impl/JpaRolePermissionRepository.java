package io.ontoaxis.basic.repository.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.entity.SysRolePermission;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.core.event.UpdateEntityEvent;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色权限关联，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("rolePermissionRepository")
public class JpaRolePermissionRepository implements RolePermissionRepository {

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

	@Autowired
	private ApplicationEventPublisher applicationEventPublisher;

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaRolePermissionRepository(RoleRepositoryOperations roleRepository) {
		this.roleRepository = roleRepository;
	}

	@Override
	public Set<String> findEffectivePermissionCodes(AuthenticatedIdentity identity) {
		if (this.sharedEntityManager.isEmpty())
			return Set.of();
		return new HashSet<>(entityManager().createQuery(
				"select distinct p.code from SysPermission p join SysRolePermission rp on rp.permissionId=p.id join SysRole r on r.id=rp.roleId join SysSubjectRole s on s.roleId=r.id where p.enabled=true and r.enabled=true and s.issuer=:issuer and s.subject=:subject",
				String.class)
			.setParameter("issuer", identity.issuer())
			.setParameter("subject", identity.subject())
			.getResultList());
	}

	@Override
	public List<String> findRolePermissionCodes(String roleId) {
		return entityManager().createQuery(
				"select p.code from SysPermission p join SysRolePermission rp on rp.permissionId=p.id where rp.roleId=:roleId order by p.code",
				String.class)
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.getResultList();
	}

	@Override
	public void replaceRolePermissions(String roleId, Set<String> permissions) {
		entityManager().flush();
		entityManager().createQuery("delete from SysRolePermission rp where rp.roleId=:roleId")
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.executeUpdate();
		entityManager().clear();
		grantPermissions(roleId, permissions);
	}

	@Override
	public void grantPermissions(String roleId, Set<String> permissions) {
		if (permissions.isEmpty())
			return;
		// 初始化及并发增量授权保持幂等，一次SQL绑定整个权限集合，不逐条查询。
		entityManager().flush();
		entityManager().createNativeQuery(
				"insert into sys_role_permission(role_id,permission_id) select :roleId,p.id from sys_permission p where p.code in (:codes) on conflict do nothing")
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.setParameter("codes", permissions)
			.executeUpdate();
		entityManager().clear();
	}

	@Override
	public void revokePermissions(String roleId, Set<String> permissions) {
		if (permissions.isEmpty())
			return;
		entityManager().flush();
		entityManager().createQuery(
				"delete from SysRolePermission rp where rp.roleId=:roleId and rp.permissionId in (select p.id from SysPermission p where p.code in :codes)")
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.setParameter("codes", permissions)
			.executeUpdate();
		entityManager().clear();
	}

	@Override
	public RoleDTO changePermissions(String roleId, Set<String> granted, Set<String> revoked, long version,
			WriteMetadataDTO metadata) {
		RoleDTO before = this.roleRepository.getRoleById(roleId);
		List<String> previousCodes = List.copyOf(findRolePermissionCodes(roleId));
		grantPermissions(roleId, granted);
		revokePermissions(roleId, revoked);
		this.roleRepository.incrementRoleVersion(roleId, version);
		RoleDTO after = this.roleRepository.getRoleById(roleId);
		String operation = revoked.isEmpty() ? "ROLE_PERMISSIONS_GRANTED"
				: granted.isEmpty() ? "ROLE_PERMISSIONS_REVOKED" : "ROLE_PERMISSIONS_CHANGED";
		notifyRole(before, after, operation, previousCodes, metadata);
		return after;
	}

	@Override
	public RoleDTO replacePermissionConfiguration(String roleId, Set<String> codes, long version,
			WriteMetadataDTO metadata) {
		RoleDTO before = this.roleRepository.getRoleById(roleId);
		List<String> previousCodes = List.copyOf(findRolePermissionCodes(roleId));
		replaceRolePermissions(roleId, codes);
		this.roleRepository.incrementRoleVersion(roleId, version);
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
		var role = entityManager().find(SysRole.class, after.id());
		this.applicationEventPublisher.publishEvent(new UpdateEntityEvent(role));
		SystemAuditEvents.publish(this.applicationEventPublisher, SysRolePermission.class, before, after,
				new DataChangeMetadataDTO("ROLE", after.id(), operation, metadata.actor(), null, after.version(),
						Map.of("previousPermissionCodes", previousCodes, "permissionCodes",
								List.copyOf(findRolePermissionCodes(after.id())))));
	}

}
