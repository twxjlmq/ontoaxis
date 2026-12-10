package io.ontoaxis.basic.repository;

import io.ontoaxis.basic.repository.impl.JpaSystemInitializationRepository;

/**
 * 定义系统初始化状态的持久边界，不根据账号数量或管理员数量推断首次使用。
 *
 * <p>
 * {@link JpaSystemInitializationRepository} 使用固定状态行串行化初始化。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SystemInitializationRepository {

	/**
	 * 锁定迁移创建的唯一状态行并读取完成状态。
	 * @return 已完成时为 true
	 * @throws IllegalStateException 状态行丢失，禁止自动重新初始化
	 */
	boolean lockAndIsInitialized() throws IllegalStateException;

	/** 标记初始化完成，必须与授权写入在同一事务中。 */
	void markInitialized() throws IllegalStateException;

}
