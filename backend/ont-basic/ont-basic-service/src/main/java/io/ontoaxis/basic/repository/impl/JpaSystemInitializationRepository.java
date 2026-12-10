package io.ontoaxis.basic.repository.impl;

import jakarta.persistence.LockModeType;

import io.ontoaxis.core.repository.jpa.JpaOperations;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.entity.SysInitializationState;
import io.ontoaxis.basic.repository.SystemInitializationRepository;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护首次初始化状态，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see JpaOperations
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("systemInitializationRepository")
public class JpaSystemInitializationRepository extends JpaOperations<SysInitializationState, String>
		implements SystemInitializationRepository {

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 */
	public JpaSystemInitializationRepository() {
		super(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
	}

	@Override
	public boolean lockAndIsInitialized() throws IllegalStateException {
		var rows = query("select s from SysInitializationState s where s.id=:id", SysInitializationState.class, "id",
				"1")
			.setLockMode(LockModeType.PESSIMISTIC_WRITE)
			.getResultList();
		if (rows.isEmpty())
			throw new IllegalStateException("系统初始化状态行缺失，拒绝重新初始化；请检查数据库完整性");
		entityManager().refresh(rows.getFirst(), LockModeType.PESSIMISTIC_WRITE);
		return rows.getFirst().getInitialized();
	}

	@Override
	public void markInitialized() throws IllegalStateException {
		int changed = update(
				"update SysInitializationState s set s.initialized=true,s.completedAt=:time where s.id=:id and s.initialized=false",
				"id", "1", "time", java.time.LocalDateTime.now());
		if (changed != 1)
			throw new IllegalStateException("系统初始化状态未按预期完成");
	}

}
