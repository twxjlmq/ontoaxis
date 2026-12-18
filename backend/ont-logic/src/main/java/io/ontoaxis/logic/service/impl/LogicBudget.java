package io.ontoaxis.logic.service.impl;

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.logic.config.LogicProperties;

/**
 * 一次调用的资源预算，运行整组断言时也只启动一次计时。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class LogicBudget {

	private final LogicProperties limits;

	private final LongSupplier clock;

	private final long deadline;

	private int remaining;

	/**
	 * @param limits 进程配置
	 * @param clock 单调时钟，单位为纳秒
	 */
	LogicBudget(LogicProperties limits, LongSupplier clock) {
		this.limits = limits;
		this.clock = clock;
		this.deadline = clock.getAsLong() + TimeUnit.MILLISECONDS.toNanos(limits.timeoutMs());
		this.remaining = limits.maxCharacters();
	}

	/**
	 * 在块边界和集合迭代中检查截止时间。
	 */
	void checkTime() {
		if (this.clock.getAsLong() - this.deadline >= 0 || Thread.currentThread().isInterrupted()) {
			throw new BusinessException(408, "LOGIC_TIMEOUT", "函数执行超时或已中断");
		}
	}

	/**
	 * @param depth 从输入到当前块经过的计算层数
	 */
	void checkDepth(int depth) {
		if (depth > this.limits.maxDepth()) {
			throw new BusinessException(422, "LOGIC_DEPTH", "函数计算路径超过允许深度");
		}
	}

	/**
	 * @param count 当前集合的元素数
	 */
	void checkItems(int count) {
		checkTime();
		if (count > this.limits.maxItems()) {
			throw new BusinessException(413, "LOGIC_LIMIT", "集合元素过多，请减少输入规模");
		}
	}

	/**
	 * @param length 本次处理的输入或结果文本长度
	 */
	void consume(int length) {
		checkTime();
		if (length > 8192 || length > this.remaining) {
			throw new BusinessException(413, "LOGIC_LIMIT", "单个值或本次计算的累计字符数超限");
		}
		this.remaining -= length;
	}

}
