package io.ontoaxis.basic.repository.impl;

import java.util.ArrayList;
import java.util.UUID;

import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.repository.jpa.JpaOperations;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.entity.SysRoleDataScopeTarget;
import io.ontoaxis.basic.repository.RoleDataScopeTargetRepository;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护角色范围目标，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see JpaOperations
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("roleDataScopeTargetRepository")
public class JpaRoleDataScopeTargetRepository extends JpaOperations<SysRoleDataScopeTarget, String>
		implements RoleDataScopeTargetRepository {

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaRoleDataScopeTargetRepository() {
		super(() -> new BusinessException(503, "DATABASE_REQUIRED", "数据权限需要业务数据库"));
	}

	@Override
	public RoleDataScopeTargetsDTO findTargets(String roleId) {
		var rows = query(
				"select t from SysRoleDataScopeTarget t where t.roleId=:roleId order by t.targetType,t.targetId",
				SysRoleDataScopeTarget.class, "roleId", stringIdentifier(roleId))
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
	public void replaceTargets(String roleId, RoleDataScopeTargetsDTO targets) {
		update("delete from SysRoleDataScopeTarget t where t.roleId=:roleId", "roleId", stringIdentifier(roleId));
		for (var user : targets.users()) {
			var target = newTarget(roleId, "USER", user.id(), user.displayName());
			target.setUsername(user.username());
			target.setEnabled(user.enabled());
			entityManager().persist(target);
		}
		for (var department : targets.departments()) {
			var target = newTarget(roleId, "DEPARTMENT", department.id(), department.name());
			target.setParentId(department.parentId());
			target.setPath(department.path());
			target.setHasChildren(department.hasChildren());
			entityManager().persist(target);
		}
		entityManager().flush();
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
		target.setRoleId(stringIdentifier(roleId));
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
