package io.ontoaxis.platform.event;

import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 在基础设施层统一处理提交后投递，逐个隔离消费者异常，不建立全局业务锁。
 * <p>
 * 事务状态仅用于选择通知时机，不断言业务必须有事务；无事务时立即通知。 不使用异步线程或持久化队列，不承诺故障后的可靠送达。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class DefaultDataChangePublisher implements DataChangePublisher {

	private static final Logger logger = LoggerFactory.getLogger(DefaultDataChangePublisher.class);

	private final Supplier<? extends Iterable<DataChangeConsumer>> consumers;

	/**
	 * 延迟获取消费者，避免业务装配与消费者之间的初始化循环。
	 * @param consumers 当前消费者提供者
	 */
	public DefaultDataChangePublisher(Supplier<? extends Iterable<DataChangeConsumer>> consumers) {
		this.consumers = consumers;
	}

	@Override
	public void publish(DataChangeEvent change) {
		try {
			if (TransactionSynchronizationManager.isSynchronizationActive()
					&& TransactionSynchronizationManager.isActualTransactionActive()) {
				TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
					@Override
					public void afterCommit() {
						dispatch(change);
					}
				});
			}
			else {
				dispatch(change);
			}
		}
		catch (RuntimeException exception) {
			logger.warn("变更通知安排失败，业务结果不受影响，分类={}", exception.getClass().getSimpleName());
		}
	}

	/**
	 * 各消费者独立隔离失败；不输出载荷、请求、凭据或异常消息。
	 * @param change 已提交变更
	 */
	private void dispatch(DataChangeEvent change) {
		try {
			for (DataChangeConsumer consumer : this.consumers.get()) {
				try {
					consumer.accept(change);
				}
				catch (RuntimeException exception) {
					logger.warn("变更消费者处理失败，consumer={}，分类={}", consumer.getClass().getSimpleName(),
							exception.getClass().getSimpleName());
				}
			}
		}
		catch (RuntimeException exception) {
			logger.warn("变更消费者获取失败，分类={}", exception.getClass().getSimpleName());
		}
	}

}
