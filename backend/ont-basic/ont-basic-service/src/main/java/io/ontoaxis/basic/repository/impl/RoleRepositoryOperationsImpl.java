package io.ontoaxis.basic.repository.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.RoleRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色定义，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class RoleRepositoryOperationsImpl implements RoleRepositoryOperations {

	private Optional<EntityManager> entityManager = Optional.empty();

	private ObjectProvider<RoleRepository> repositoryProvider;

	private ApplicationEventPublisher eventPublisher;

	/**
	 * @param factory 可缺省的 Spring JPA 实体工厂
	 * @param repositoryProvider Spring Data 仓储，调用时获取以避免片段装配循环
	 * @param eventPublisher 基础模块审计事件发布器
	 */
	@Autowired
	void configureJpa(Optional<EntityManagerFactory> factory, ObjectProvider<RoleRepository> repositoryProvider,
			ApplicationEventPublisher eventPublisher) {
		this.entityManager = factory.map(SharedEntityManagerCreator::createSharedEntityManager);
		this.repositoryProvider = repositoryProvider;
		this.eventPublisher = eventPublisher;
	}

	/**
	 * @return 基础模块使用的实体仓储
	 */
	private RoleRepository entities() {
		entityManager();
		return this.repositoryProvider.getObject();
	}

	private EntityManager entityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public RoleDTO getRoleById(String roleId) {
		return entities().findById(UuidIdentifier.normalize(roleId))
			.map(this::snapshot)
			.orElseThrow(() -> new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在"));
	}

	@Override
	public RoleDTO getRoleByIdForUpdate(String roleId) {
		var rows = entityManager().createQuery("select r from SysRole r where r.id=:id", SysRole.class)
			.setParameter("id", UuidIdentifier.normalize(roleId))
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
		role.setCode(code);
		role.setName(name);
		role.setEnabled(enabled);
		role.setBuiltin(false);
		metadata.applyRecordActor(role, true);
		entities().saveAndFlush(role);
		var after = snapshot(role);
		SystemAuditEvents.publish(this.eventPublisher, SysRole.class, null, after,
				changeMetadata(role, "ROLE_CREATED", metadata));
		return after;
	}

	@Override
	public void updateRole(String roleId, String name, boolean enabled, long version, WriteMetadataDTO metadata) {
		var entity = entities().find(UuidIdentifier.normalize(roleId));
		if (entity == null || entity.getVersion() != version)
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
		var before = snapshot(entity);
		entity.setName(name);
		entity.setEnabled(enabled);
		metadata.applyRecordActor(entity, false);
		entities().saveAndFlush(entity);
		if (entity.getVersion() == version)
			entityManager().lock(entity, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
		SystemAuditEvents.publish(this.eventPublisher, SysRole.class, before, snapshot(entity),
				changeMetadata(entity, "ROLE_UPDATED", metadata));
	}

	@Override
	public void incrementRoleVersion(String roleId, long version) {
		entityManager().flush();
		int changed = entityManager()
			.createQuery("update SysRole r set r.version=r.version+1 where r.id=:id and r.version=:version")
			.setParameter("id", UuidIdentifier.normalize(roleId))
			.setParameter("version", version)
			.executeUpdate();
		entityManager().clear();
		assertChanged(changed);
	}

	@Override
	public void deleteRole(String roleId, WriteMetadataDTO metadata) {
		var entity = entities().find(UuidIdentifier.normalize(roleId));
		if (entity == null)
			throw new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在");
		var before = snapshot(entity);
		var auditDetails = changeMetadata(entity, "ROLE_DELETED", metadata);
		prepareDelete(roleId);
		entities().deleteById(roleId);
		SystemAuditEvents.publish(this.eventPublisher, SysRole.class, before, null, auditDetails);
	}

	/**
	 * @param roleId 其权限关联须先删除的角色
	 */
	private void prepareDelete(String roleId) {
		entityManager().flush();
		entityManager().createQuery("delete from SysRolePermission rp where rp.roleId=:id")
			.setParameter("id", roleId)
			.executeUpdate();
		entityManager().clear();
	}

	/**
	 * @param entity 持久化对象
	 * @param operation 业务操作
	 * @param metadata 可信来源
	 * @return 不可变来源信息
	 */
	private DataChangeMetadataDTO changeMetadata(SysRole entity, String operation, WriteMetadataDTO metadata) {
		List<String> codes = metadata == null ? List.of() : entityManager().createQuery(
				"select p.code from SysPermission p join SysRolePermission rp on rp.permissionId=p.id where rp.roleId=:id order by p.code",
				String.class)
			.setParameter("id", UuidIdentifier.normalize(entity.getId()))
			.getResultList();
		long version = entity.getVersion() == null ? 0 : entity.getVersion();
		return new DataChangeMetadataDTO("ROLE", entity.getId(), operation, metadata == null ? null : metadata.actor(),
				null, version, Map.of("permissionCodes", List.copyOf(codes)));
	}

	@Override
	public Optional<RoleDTO> findRoleByCode(String code) {
		return entities().findByCode(code).map(this::snapshot);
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
	private RoleDTO snapshot(SysRole role) {
		return new RoleDTO(role.getId().toString(), role.getCode(), role.getName(), role.getEnabled(),
				role.getBuiltin(), role.getVersion());
	}

}
