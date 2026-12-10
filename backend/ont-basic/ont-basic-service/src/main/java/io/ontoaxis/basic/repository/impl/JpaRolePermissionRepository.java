package io.ontoaxis.basic.repository.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.DataChangeMetadataDTO;
import io.ontoaxis.core.repository.jpa.JpaOperations;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.entity.SysRolePermission;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepository;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色权限关联，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see JpaOperations
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("rolePermissionRepository")
public class JpaRolePermissionRepository extends JpaOperations<SysRolePermission, SysRolePermission.Key>
		implements RolePermissionRepository {

	private final RoleRepository roleRepository;

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaRolePermissionRepository(RoleRepository roleRepository) {
		super(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
		this.roleRepository = roleRepository;
	}

	@Override
	public Set<String> findEffectivePermissionCodes(AuthenticatedIdentity identity) {
		if (!hasEntityManager())
			return Set.of();
		return new HashSet<>(query(
				"select distinct p.code from SysPermission p join SysRolePermission rp on rp.permissionId=p.id join SysRole r on r.id=rp.roleId join SysSubjectRole s on s.roleId=r.id where p.enabled=true and r.enabled=true and s.issuer=:issuer and s.subject=:subject",
				String.class, "issuer", identity.issuer(), "subject", identity.subject())
			.getResultList());
	}

	@Override
	public List<String> findRolePermissionCodes(String roleId) {
		return query(
				"select p.code from SysPermission p join SysRolePermission rp on rp.permissionId=p.id where rp.roleId=:roleId order by p.code",
				String.class, "roleId", stringIdentifier(roleId))
			.getResultList();
	}

	@Override
	public void replaceRolePermissions(String roleId, Set<String> permissions) {
		update("delete from SysRolePermission rp where rp.roleId=:roleId", "roleId", stringIdentifier(roleId));
		grantPermissions(roleId, permissions);
	}

	@Override
	public void grantPermissions(String roleId, Set<String> permissions) {
		if (permissions.isEmpty())
			return;
		// 初始化及并发增量授权保持幂等，一次SQL绑定整个权限集合，不逐条查询。
		nativeUpdate(
				"insert into sys_role_permission(role_id,permission_id) select :roleId,p.id from sys_permission p where p.code in (:codes) on conflict do nothing",
				"roleId", stringIdentifier(roleId), "codes", permissions);
	}

	@Override
	public void revokePermissions(String roleId, Set<String> permissions) {
		if (permissions.isEmpty())
			return;
		update("delete from SysRolePermission rp where rp.roleId=:roleId and rp.permissionId in (select p.id from SysPermission p where p.code in :codes)",
				"roleId", stringIdentifier(roleId), "codes", permissions);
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
		notifyChange(before, after,
				new DataChangeMetadataDTO("ROLE", after.id(), operation, metadata.actor(), null, after.version(),
						Map.of("previousPermissionCodes", previousCodes, "permissionCodes",
								List.copyOf(findRolePermissionCodes(after.id())))));
	}

}
