package io.ontoaxis.aip.service.impl;

import java.util.function.Supplier;

import io.ontoaxis.aip.dto.EvalSourceDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 仅在同步评估调用期间向嵌套函数、助手和模型传递样本复核，作用域结束自动解绑。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class EvalSourceScope {

	private static final ScopedValue<Runnable> CHECK = ScopedValue.newInstance();

	private EvalSourceScope() {
	}

	/** 直接使用已注入的服务代理，以便每轮发出数据前获得新的授权快照。 */
	static <T> T call(EvalSourceService sources, AuthenticatedIdentity actor, EvalSourceDTO source,
			Supplier<T> action) {
		if (source == null)
			return action.get();
		return ScopedValue.where(CHECK, (Runnable) () -> sources.resolve(actor, source)).call(action::get);
	}

	/** 在每次模型交互之前调用，常规请求无绑定。 */
	static void recheck() {
		if (CHECK.isBound())
			CHECK.get().run();
	}

}
