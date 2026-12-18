package io.ontoaxis.basic.repository.impl;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.EntityManager;

import io.ontoaxis.basic.entity.SysPermission;
import io.ontoaxis.basic.repository.PermissionRepository;
import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护权限目录，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("permissionRepository")
public class JpaPermissionRepository implements PermissionRepository {

	private final Optional<EntityManager> entityManager;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 */
	public JpaPermissionRepository(Optional<EntityManager> entityManager) {
		this.entityManager = entityManager;
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public List<String> findEnabledPermissionCodes(List<String> codes) {
		requireEntityManager();
		if (codes.isEmpty())
			return List.of();
		return requireEntityManager()
			.createQuery("select p.code from SysPermission p where p.enabled=true and p.code in :codes", String.class)
			.setParameter("codes", codes)
			.getResultList();
	}

	@Override
	public void synchronizePermissionDefinitions(List<PermissionDefinition> definitions) {
		// 并发启动时原子upsert只更新名称，绝不重置停用状态、主键或普通角色授权。
		for (var definition : definitions) {
			requireEntityManager().flush();
			requireEntityManager().createNativeQuery("""
					insert into sys_permission(code,name)
					values (:code,:name)
					on conflict(code) do update
					set name=excluded.name,update_time=localtimestamp,updater_id=null,updater=null
					where sys_permission.name is distinct from excluded.name
					""")
				.setParameter("code", definition.code())
				.setParameter("name", definition.name())
				.executeUpdate();
			requireEntityManager().clear();
		}
	}

}
