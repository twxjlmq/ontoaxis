package io.ontoaxis.basic.repository.impl;

import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;

import io.ontoaxis.basic.entity.SysInitializationState;
import io.ontoaxis.basic.repository.SystemInitializationRepository;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护首次初始化状态，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("systemInitializationRepository")
public class JpaSystemInitializationRepository implements SystemInitializationRepository {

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
	public boolean lockAndIsInitialized() throws IllegalStateException {
		var rows = entityManager()
			.createQuery("select s from SysInitializationState s where s.id=:id", SysInitializationState.class)
			.setParameter("id", "1")
			.setLockMode(LockModeType.PESSIMISTIC_WRITE)
			.getResultList();
		if (rows.isEmpty())
			throw new IllegalStateException("系统初始化状态行缺失，拒绝重新初始化；请检查数据库完整性");
		entityManager().refresh(rows.getFirst(), LockModeType.PESSIMISTIC_WRITE);
		return rows.getFirst().getInitialized();
	}

	@Override
	public void markInitialized() throws IllegalStateException {
		entityManager().flush();
		int changed = entityManager().createQuery(
				"update SysInitializationState s set s.initialized=true,s.completedAt=:time where s.id=:id and s.initialized=false")
			.setParameter("id", "1")
			.setParameter("time", java.time.LocalDateTime.now())
			.executeUpdate();
		entityManager().clear();
		if (changed != 1)
			throw new IllegalStateException("系统初始化状态未按预期完成");
	}

}
