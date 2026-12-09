package io.ontoaxis.platform.event;

/**
 * 投递成功业务变更，事务内延迟到提交成功后，消费者异常不影响业务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DataChangePublisher {

	/**
	 * 安排变更通知，不保证持久化投递或重试。
	 * @param change 已冻结的业务变更
	 */
	void publish(DataChangeEvent change);

}
