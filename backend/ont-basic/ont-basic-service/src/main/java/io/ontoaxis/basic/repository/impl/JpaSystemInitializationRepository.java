package io.ontoaxis.basic.repository.impl;

import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import io.ontoaxis.basic.entity.SysInitializationState;
import io.ontoaxis.basic.repository.SystemInitializationRepository;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护首次初始化状态，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("systemInitializationRepository")
public class JpaSystemInitializationRepository implements SystemInitializationRepository {

	private final Optional<EntityManager> entityManager;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 */
	public JpaSystemInitializationRepository(Optional<EntityManager> entityManager) {
		this.entityManager = entityManager;
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public boolean lockAndIsInitialized() throws IllegalStateException {
		var rows = requireEntityManager()
			.createQuery("select s from SysInitializationState s where s.id=:id", SysInitializationState.class)
			.setParameter("id", "1")
			.setLockMode(LockModeType.PESSIMISTIC_WRITE)
			.getResultList();
		if (rows.isEmpty())
			throw new IllegalStateException("系统初始化状态行缺失，拒绝重新初始化；请检查数据库完整性");
		requireEntityManager().refresh(rows.getFirst(), LockModeType.PESSIMISTIC_WRITE);
		return rows.getFirst().getInitialized();
	}

	@Override
	public void markInitialized() throws IllegalStateException {
		requireEntityManager().flush();
		int changed = requireEntityManager().createQuery(
				"update SysInitializationState s set s.initialized=true,s.completedAt=:time where s.id=:id and s.initialized=false")
			.setParameter("id", "1")
			.setParameter("time", java.time.LocalDateTime.now())
			.executeUpdate();
		requireEntityManager().clear();
		if (changed != 1)
			throw new IllegalStateException("系统初始化状态未按预期完成");
	}

}
