package io.ontoaxis.core.repository;

/**
 * 封装技术资源行锁，不向授权服务或数据提供者暴露事务控制。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ResourceLockOperations {

	/**
	 * 锁定已由初始化脚本创建的资源记录，直到调用方完整业务事务提交或回滚。
	 * @param lockKey 具体业务资源键，不能为空且不超过128字符
	 * @throws IllegalStateException 资源记录缺失，拒绝在没有锁的情况下继续写入
	 */
	void lockResource(String lockKey) throws IllegalStateException;

}
