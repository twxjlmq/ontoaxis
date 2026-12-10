package io.ontoaxis.core.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 为 Spring 事务事件监听提供统一异常边界，不管理事务或分发消费者。
 * <p>
 * Spring 决定提交后的监听时机；无事务时直接执行。每个监听器独立隔离 运行时异常，避免辅助处理影响业务结果或其他监听器。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class AbstractDataChangeListener {

	private static final Logger logger = LoggerFactory.getLogger(AbstractDataChangeListener.class);

	/**
	 * Spring 原生事务事件入口，不输出事件载荷或异常原文。
	 * @param change 当前业务变更
	 */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public final void onDataChange(DataChangeEvent change) {
		try {
			handleChange(change);
		}
		catch (RuntimeException exception) {
			logger.warn("变更监听器处理失败，listener={}，分类={}", getClass().getSimpleName(),
					exception.getClass().getSimpleName());
		}
	}

	/**
	 * 由具体监听器选择适用资源和处理用途。
	 * @param change 已提交的变更，无事务时为已完成写入
	 */
	protected abstract void handleChange(DataChangeEvent change);

}
