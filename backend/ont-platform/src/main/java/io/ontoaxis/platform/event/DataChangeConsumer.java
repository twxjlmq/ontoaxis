package io.ontoaxis.platform.event;

/**
 * 独立消费变更事实，由实现决定用途和适用资源，不影响其他消费者。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DataChangeConsumer {

	/**
	 * 处理已提交的变更，无事务的用例在写入完成后立即通知。
	 * @param change 业务变更事实
	 */
	void accept(DataChangeEvent change);

}
