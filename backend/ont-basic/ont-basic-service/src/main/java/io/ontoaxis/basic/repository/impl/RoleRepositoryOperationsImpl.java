package io.ontoaxis.basic.repository.impl;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.RoleRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色定义，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class RoleRepositoryOperationsImpl implements RoleRepositoryOperations {

	private final Optional<EntityManager> entityManager;

	private final ObjectProvider<RoleRepository> repositoryProvider;

	private final ApplicationEventPublisher eventPublisher;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 * @param repositoryProvider 延迟获取当前片段所属的 Spring Data 仓储，避免循环依赖
	 * @param eventPublisher 实体变更及审计事件发布器
	 */
	public RoleRepositoryOperationsImpl(Optional<EntityManager> entityManager,
			ObjectProvider<RoleRepository> repositoryProvider, ApplicationEventPublisher eventPublisher) {
		this.entityManager = entityManager;
		this.repositoryProvider = repositoryProvider;
		this.eventPublisher = eventPublisher;
	}

	/**
	 * @return 基础模块使用的实体仓储
	 */
	private RoleRepository requireRepository() {
		requireEntityManager();
		return this.repositoryProvider.getObject();
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public RoleDTO getRoleById(String roleId) {
		return requireRepository().findById(UuidIdentifier.normalize(roleId))
			.map(this::snapshot)
			.orElseThrow(() -> new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在"));
	}

	@Override
	public RoleDTO getRoleByIdForUpdate(String roleId) {
		var rows = requireEntityManager().createQuery("select r from SysRole r where r.id=:id", SysRole.class)
			.setParameter("id", UuidIdentifier.normalize(roleId))
			.setLockMode(LockModeType.PESSIMISTIC_WRITE)
			.getResultList();
		if (rows.isEmpty())
			throw new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在");
		// 锁定查询必须刷新已有一级缓存，确保同事务JDBC写入后也验证数据库实际版本。
		requireEntityManager().refresh(rows.getFirst(), LockModeType.PESSIMISTIC_WRITE);
		return snapshot(rows.getFirst());
	}

	@Override
	public AccessPage<RoleDTO> findRoles(String q, int page, int size) {
		var result = requireRepository().findAll(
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
		requireRepository().saveAndFlush(role);
		var after = snapshot(role);
		SystemAuditEvents.publish(this.eventPublisher, SysRole.class, null, after,
				changeMetadata(role, "ROLE_CREATED", metadata));
		return after;
	}

	@Override
	public RoleDTO updateRole(String roleId, String name, boolean enabled, long version, WriteMetadataDTO metadata) {
		var entity = requireRepository().find(UuidIdentifier.normalize(roleId));
		if (entity == null || entity.getVersion() != version)
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
		var before = snapshot(entity);
		entity.setName(name);
		entity.setEnabled(enabled);
		metadata.applyRecordActor(entity, false);
		requireRepository().saveAndFlush(entity);
		if (entity.getVersion() == version)
			requireEntityManager().lock(entity, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
		RoleDTO after = snapshot(entity);
		SystemAuditEvents.publish(this.eventPublisher, SysRole.class, before, after,
				changeMetadata(entity, "ROLE_UPDATED", metadata));
		return after;
	}

	@Override
	public void incrementRoleVersion(String roleId, long version, WriteMetadataDTO metadata) {
		requireEntityManager().flush();
		int changed = requireEntityManager().createQuery("""
				update SysRole r
				set r.version=r.version+1, r.updaterId=:actorId, r.updater=:actorName, r.updateTime=local datetime
				where r.id=:id and r.version=:version
				""")
			.setParameter("id", UuidIdentifier.normalize(roleId))
			.setParameter("version", version)
			.setParameter("actorId", RecordAuditUtils.actorId(metadata.actor()))
			.setParameter("actorName", metadata.actor().recordName())
			.executeUpdate();
		requireEntityManager().clear();
		assertChanged(changed);
	}

	@Override
	public void deleteRole(String roleId, WriteMetadataDTO metadata) {
		var entity = requireRepository().find(UuidIdentifier.normalize(roleId));
		if (entity == null)
			throw new BusinessException(404, "ROLE_NOT_FOUND", "角色不存在");
		var before = snapshot(entity);
		var auditDetails = changeMetadata(entity, "ROLE_DELETED", metadata);
		prepareDelete(roleId);
		requireRepository().deleteById(roleId);
		SystemAuditEvents.publish(this.eventPublisher, SysRole.class, before, null, auditDetails);
	}

	/**
	 * @param roleId 其权限关联须先删除的角色
	 */
	private void prepareDelete(String roleId) {
		requireEntityManager().flush();
		requireEntityManager().createQuery("delete from SysRolePermission rp where rp.roleId=:id")
			.setParameter("id", roleId)
			.executeUpdate();
		requireEntityManager().clear();
	}

	/**
	 * @param entity 持久化对象
	 * @param operation 业务操作
	 * @param metadata 可信来源
	 * @return 不可变来源信息
	 */
	private DataChangeMetadataDTO changeMetadata(SysRole entity, String operation, WriteMetadataDTO metadata) {
		List<String> codes = metadata == null ? List.of() : requireEntityManager().createQuery(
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
		return requireRepository().findByCode(code).map(this::snapshot);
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
				role.getBuiltin(), role.getVersion(), RecordAuditDTO.from(role));
	}

}
