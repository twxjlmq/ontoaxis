package io.ontoaxis.llm.support;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * 同步文本请求的用量回执。嵌套请求退出后恢复外层接收器，调用方无需依赖供应商客户端。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class ModelUsage {

	private static final ScopedValue<BiConsumer<Integer, Integer>> USAGE = ScopedValue.newInstance();

	private ModelUsage() {
	}

	/**
	 * 在单次同步文本请求期间接收真实的 Token 用量。无回执时不推算用量。
	 * @param receiver 输入和输出 Token 接收器
	 * @param request 模型请求
	 * @return 模型返回值
	 */
	public static String withUsage(BiConsumer<Integer, Integer> receiver, Supplier<String> request) {
		return ScopedValue.where(USAGE, receiver).call(request::get);
	}

	/**
	 * @return 当前调用指定的 Token 接收器，未订阅时为空
	 */
	public static BiConsumer<Integer, Integer> receiver() {
		return USAGE.isBound() ? USAGE.get() : null;
	}

}
