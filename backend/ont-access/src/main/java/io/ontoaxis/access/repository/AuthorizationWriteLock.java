package io.ontoaxis.access.repository;

/**
 * 协调授权变更和业务写入的事务锁。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationWriteLock {

	/**
	 * 判断是否装配业务数据源。
	 * @return 是否提供数据库上下文
	 */
	boolean hasDataSource();

	/** 在当前事务获取统一授权写锁，调用方须保持事务直到业务提交。 */
	void acquireAuthorizationWriteLock();

}
