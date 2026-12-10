package io.ontoaxis.basic.repository.impl;

import jakarta.persistence.LockModeType;

import io.ontoaxis.basic.entity.SysResourceLock;
import io.ontoaxis.core.repository.ResourceLockOperations;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jpa.JpaOperations;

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
public class JpaResourceLockRepository extends JpaOperations<SysResourceLock, String>
		implements ResourceLockOperations {

	/** 创建共享JPA技术操作，事务由完整业务用例声明。 */
	public JpaResourceLockRepository() {
		super(() -> new BusinessException(503, "RESOURCE_LOCK_UNAVAILABLE", "资源并发控制需要业务数据库"));
	}

	@Override
	public void lockResource(String lockKey) throws IllegalStateException {
		Assert.hasText(lockKey, "资源锁键不能为空");
		Assert.isTrue(lockKey.length() <= 128, "资源锁键不能超过128字符");
		boolean missing = query("select l from SysResourceLock l where l.id=:lockKey", SysResourceLock.class, "lockKey",
				lockKey)
			.setLockMode(LockModeType.PESSIMISTIC_WRITE)
			.getResultList()
			.isEmpty();
		if (missing)
			throw new IllegalStateException("资源锁记录缺失：" + lockKey);
	}

}
