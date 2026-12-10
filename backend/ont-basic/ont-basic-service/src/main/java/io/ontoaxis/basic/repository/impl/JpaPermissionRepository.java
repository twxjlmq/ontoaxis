package io.ontoaxis.basic.repository.impl;

import java.util.List;

import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.core.repository.jpa.JpaOperations;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.entity.SysPermission;
import io.ontoaxis.basic.repository.PermissionRepository;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护权限目录，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see JpaOperations
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("permissionRepository")
public class JpaPermissionRepository extends JpaOperations<SysPermission, String> implements PermissionRepository {

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaPermissionRepository() {
		super(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public List<String> findEnabledPermissionCodes(List<String> codes) {
		entityManager();
		if (codes.isEmpty())
			return List.of();
		return query("select p.code from SysPermission p where p.enabled=true and p.code in :codes", String.class,
				"codes", codes)
			.getResultList();
	}

	@Override
	public void synchronizePermissionDefinitions(List<PermissionDefinition> definitions) {
		// 并发启动时原子upsert只更新名称，绝不重置停用状态、主键或普通角色授权。
		for (var definition : definitions) {
			nativeUpdate(
					"insert into sys_permission(code,name) values (:code,:name) on conflict(code) do update set name=excluded.name",
					"code", definition.code(), "name", definition.name());
		}
	}

}
