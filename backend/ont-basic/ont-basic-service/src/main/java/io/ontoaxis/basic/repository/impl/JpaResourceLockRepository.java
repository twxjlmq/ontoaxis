package io.ontoaxis.basic.repository.impl;

import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;

import io.ontoaxis.basic.entity.SysResourceLock;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.ResourceLockOperations;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;
import org.springframework.util.Assert;

/**
 * 使用资源键对应记录的数据库行锁；不创建独立事务，不扩大为全局锁或表锁。
 *
 * @see ResourceLockOperations
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JpaResourceLockRepository implements ResourceLockOperations {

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
			.orElseThrow(() -> new BusinessException(503, "RESOURCE_LOCK_UNAVAILABLE", "资源并发控制需要业务数据库"));
	}

	@Override
	public void lockResource(String lockKey) throws IllegalStateException {
		Assert.hasText(lockKey, "资源锁键不能为空");
		Assert.isTrue(lockKey.length() <= 128, "资源锁键不能超过128字符");
		boolean missing = entityManager()
			.createQuery("select l from SysResourceLock l where l.id=:lockKey", SysResourceLock.class)
			.setParameter("lockKey", lockKey)
			.setLockMode(LockModeType.PESSIMISTIC_WRITE)
			.getResultList()
			.isEmpty();
		if (missing)
			throw new IllegalStateException("资源锁记录缺失：" + lockKey);
	}

}
