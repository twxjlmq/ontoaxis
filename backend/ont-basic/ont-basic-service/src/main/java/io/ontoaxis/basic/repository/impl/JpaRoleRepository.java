package io.ontoaxis.basic.repository.impl;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.basic.entity.SysRole;
import jakarta.persistence.LockModeType;

import io.ontoaxis.core.dto.DataChangeMetadataDTO;
import io.ontoaxis.core.repository.jpa.AbstractJpaRepository;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.repository.RoleRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色定义，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see AbstractJpaRepository
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("roleRepository")
public class JpaRoleRepository extends AbstractJpaRepository<SysRole> implements RoleRepository {

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaRoleRepository() {
		super(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public RoleDTO getRoleById(String roleId) {
		return entities().findById(stringIdentifier(roleId))
			.map(this::snapshot)
			.orElseThrow(() -> new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在"));
	}

	@Override
	public RoleDTO getRoleByIdForUpdate(String roleId) {
		var rows = query("select r from SysRole r where r.id=:id", SysRole.class, "id", stringIdentifier(roleId))
			.setLockMode(LockModeType.PESSIMISTIC_WRITE)
			.getResultList();
		if (rows.isEmpty())
			throw new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在");
		// 锁定查询必须刷新已有一级缓存，确保同事务JDBC写入后也验证数据库实际版本。
		entityManager().refresh(rows.getFirst(), LockModeType.PESSIMISTIC_WRITE);
		return snapshot(rows.getFirst());
	}

	@Override
	public AccessPage<RoleDTO> findRoles(String q, int page, int size) {
		var result = entities().findAll(
				(root, query, builder) -> builder.or(
						builder.gt(builder.locate(builder.lower(root.get("code")), q.toLowerCase(Locale.ROOT)), 0),
						builder.gt(builder.locate(builder.lower(root.get("name")), q.toLowerCase(Locale.ROOT)), 0)),
				PageRequest.of(page - 1, size, Sort.by("code")));
		return new AccessPage<>(result.getContent().stream().map(this::snapshot).toList(), result.getTotalElements());
	}

	@Override
	public RoleDTO insertRole(String code, String name, boolean enabled, WriteMetadataDTO metadata) {
		if (findRoleByCode(code).isPresent())
			throw new BusinessException(409, "ROLE_EXISTS", "角色编码已存在");
		var role = new SysRole();
		role.setId(UUID.randomUUID().toString());
		role.setCode(code);
		role.setName(name);
		role.setEnabled(enabled);
		role.setBuiltin(false);
		save(role, changeMetadata(role, "ROLE_CREATED", metadata));
		return snapshot(role);
	}

	@Override
	public void updateRole(String roleId, String name, boolean enabled, long version, WriteMetadataDTO metadata) {
		var entity = find(roleId);
		if (entity == null || entity.getVersion() != version)
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
		entity.setName(name);
		entity.setEnabled(enabled);
		update(entity, changeMetadata(entity, "ROLE_UPDATED", metadata));
	}

	@Override
	public void incrementRoleVersion(String roleId, long version) {
		assertChanged(update("update SysRole r set r.version=r.version+1 where r.id=:id and r.version=:version", "id",
				stringIdentifier(roleId), "version", version));
	}

	@Override
	public void deleteRole(String roleId, WriteMetadataDTO metadata) {
		var entity = find(roleId);
		if (entity == null)
			throw new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在");
		delete(roleId, changeMetadata(entity, "ROLE_DELETED", metadata));
	}

	@Override
	protected void beforeDelete(SysRole entity) {
		update("delete from SysRolePermission rp where rp.roleId=:id", "id", stringIdentifier(entity.getId()));
	}

	@Override
	protected void beforeBatchDelete(List<SysRole> entities) {
		update("delete from SysRolePermission rp where rp.roleId in :ids", "ids",
				entities.stream().map(entity -> stringIdentifier(entity.getId())).toList());
	}

	@Override
	protected String identifier(String id) {
		return stringIdentifier(id);
	}

	@Override
	protected DataChangeMetadataDTO defaultMetadata(SysRole entity, String operation) {
		return changeMetadata(entity,
				"ROLE_" + ("CREATE".equals(operation) ? "CREATED" : "UPDATE".equals(operation) ? "UPDATED" : "DELETED"),
				null);
	}

	/**
	 * @param entity 持久化对象
	 * @param operation 业务操作
	 * @param metadata 可信来源
	 * @return 不可变来源信息
	 */
	private DataChangeMetadataDTO changeMetadata(SysRole entity, String operation, WriteMetadataDTO metadata) {
		List<String> codes = metadata == null ? List.of() : query(
				"select p.code from SysPermission p join SysRolePermission rp on rp.permissionId=p.id where rp.roleId=:id order by p.code",
				String.class, "id", stringIdentifier(entity.getId()))
			.getResultList();
		long version = entity.getVersion() == null ? 0 : entity.getVersion();
		if ("ROLE_UPDATED".equals(operation) && metadata != null)
			version++;
		return new DataChangeMetadataDTO("ROLE", entity.getId(), operation, metadata == null ? null : metadata.actor(),
				null, version, Map.of("permissionCodes", List.copyOf(codes)));
	}

	@Override
	public Optional<RoleDTO> findRoleByCode(String code) {
		return query("select r from SysRole r where r.code=:code", SysRole.class, "code", code).getResultList()
			.stream()
			.findFirst()
			.map(this::snapshot);
	}

	/**
	 * @param changed 实际写入行数
	 */
	private void assertChanged(int changed) {
		if (changed != 1)
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
	}

	/**
	 * @param role JPA实体
	 * @return 脱离持久化上下文的不可变快照
	 */
	protected RoleDTO snapshot(SysRole role) {
		return new RoleDTO(role.getId().toString(), role.getCode(), role.getName(), role.getEnabled(),
				role.getBuiltin(), role.getVersion());
	}

}
