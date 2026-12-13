package io.ontoaxis.basic.repository.impl;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.basic.entity.SysPermission;
import io.ontoaxis.basic.repository.PermissionRepository;
import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护权限目录，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("permissionRepository")
public class JpaPermissionRepository implements PermissionRepository {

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

	@Override
	public List<String> findEnabledPermissionCodes(List<String> codes) {
		entityManager();
		if (codes.isEmpty())
			return List.of();
		return entityManager()
			.createQuery("select p.code from SysPermission p where p.enabled=true and p.code in :codes", String.class)
			.setParameter("codes", codes)
			.getResultList();
	}

	@Override
	public void synchronizePermissionDefinitions(List<PermissionDefinition> definitions) {
		// 并发启动时原子upsert只更新名称，绝不重置停用状态、主键或普通角色授权。
		for (var definition : definitions) {
			entityManager().flush();
			entityManager().createNativeQuery(
					"insert into sys_permission(code,name) values (:code,:name) on conflict(code) do update set name=excluded.name")
				.setParameter("code", definition.code())
				.setParameter("name", definition.name())
				.executeUpdate();
			entityManager().clear();
		}
	}

}
