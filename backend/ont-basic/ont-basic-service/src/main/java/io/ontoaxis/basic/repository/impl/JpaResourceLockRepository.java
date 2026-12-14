package io.ontoaxis.basic.repository.impl;

import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import io.ontoaxis.basic.entity.SysResourceLock;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.ResourceLockOperations;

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

	private final Optional<EntityManager> entityManager;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 */
	public JpaResourceLockRepository(Optional<EntityManager> entityManager) {
		this.entityManager = entityManager;
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager
			.orElseThrow(() -> new BusinessException(503, "RESOURCE_LOCK_UNAVAILABLE", "资源并发控制需要业务数据库"));
	}

	@Override
	public void lockResource(String lockKey) throws IllegalStateException {
		Assert.hasText(lockKey, "资源锁键不能为空");
		Assert.isTrue(lockKey.length() <= 128, "资源锁键不能超过128字符");
		boolean missing = requireEntityManager()
			.createQuery("select l from SysResourceLock l where l.id=:lockKey", SysResourceLock.class)
			.setParameter("lockKey", lockKey)
			.setLockMode(LockModeType.PESSIMISTIC_WRITE)
			.getResultList()
			.isEmpty();
		if (missing)
			throw new IllegalStateException("资源锁记录缺失：" + lockKey);
	}

}
