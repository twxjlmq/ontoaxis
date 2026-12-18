package io.ontoaxis.basic.repository.impl;

import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysRoleDataScopeTarget;
import io.ontoaxis.basic.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色范围目标，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("roleDataScopeTargetRepository")
public class JpaRoleDataScopeTargetRepository implements RoleDataScopeTargetRepository {

	private final Optional<EntityManager> entityManager;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 */
	public JpaRoleDataScopeTargetRepository(Optional<EntityManager> entityManager) {
		this.entityManager = entityManager;
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(503, "DATABASE_REQUIRED", "数据权限需要业务数据库"));
	}

	@Override
	public RoleDataScopeTargetsDTO findTargets(String roleId) {
		var rows = requireEntityManager()
			.createQuery(
					"select t from SysRoleDataScopeTarget t where t.roleId=:roleId order by t.targetType,t.targetId",
					SysRoleDataScopeTarget.class)
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.setMaxResults(201)
			.getResultList();
		if (rows.size() > 200)
			throw new BusinessException(503, "DATA_SCOPE_LIMIT", "自定义范围目标过多");
		var users = new ArrayList<DirectoryUser>();
		var departments = new ArrayList<DirectoryDepartment>();
		for (var row : rows) {
			if ("USER".equals(row.getTargetType()))
				users.add(new DirectoryUser(row.getTargetId(), row.getUsername(), row.getDisplayName(),
						row.getEnabled()));
			else
				departments.add(new DirectoryDepartment(row.getTargetId(), row.getParentId(), row.getDisplayName(),
						row.getPath(), row.getHasChildren()));
		}
		return new RoleDataScopeTargetsDTO(users, departments);
	}

	@Override
	public void replaceTargets(String roleId, RoleDataScopeTargetsDTO targets, WriteMetadataDTO metadata) {
		requireEntityManager().flush();
		requireEntityManager().createQuery("delete from SysRoleDataScopeTarget t where t.roleId=:roleId")
			.setParameter("roleId", UuidIdentifier.normalize(roleId))
			.executeUpdate();
		requireEntityManager().clear();
		for (var user : targets.users()) {
			var target = newTarget(roleId, "USER", user.id(), user.displayName());
			target.setUsername(user.username());
			target.setEnabled(user.enabled());
			metadata.applyRecordActor(target, true);
			requireEntityManager().persist(target);
		}
		for (var department : targets.departments()) {
			var target = newTarget(roleId, "DEPARTMENT", department.id(), department.name());
			target.setParentId(department.parentId());
			target.setPath(department.path());
			target.setHasChildren(department.hasChildren());
			metadata.applyRecordActor(target, true);
			requireEntityManager().persist(target);
		}
		requireEntityManager().flush();
	}

	/**
	 * @param roleId 角色
	 * @param type 目标类别
	 * @param id 外部稳定标识
	 * @param name 展示快照
	 * @return 新目标实体
	 */
	private SysRoleDataScopeTarget newTarget(String roleId, String type, String id, String name) {
		var target = new SysRoleDataScopeTarget();
		target.setId(UUID.randomUUID().toString());
		target.setRoleId(UuidIdentifier.normalize(roleId));
		target.setTargetType(type);
		target.setTargetId(id);
		target.setDisplayName(name);
		target.setUsername("");
		target.setEnabled(true);
		target.setPath("");
		target.setHasChildren(false);
		return target;
	}

}
