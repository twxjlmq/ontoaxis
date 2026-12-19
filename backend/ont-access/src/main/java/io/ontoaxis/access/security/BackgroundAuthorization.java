package io.ontoaxis.access.security;

import java.util.function.Supplier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 为已核验目录、账号状态及任务授权的同步工作线程绑定执行主体。 仅在调用栈内提供身份，不缓存权限，不替换 HTTP 或外部调用身份。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class BackgroundAuthorization {

	private static final ScopedValue<AuthenticatedIdentity> ACTOR = ScopedValue.newInstance();

	/**
	 * 只通过静态作用域使用。
	 */
	private BackgroundAuthorization() {
	}

	/**
	 * 仅允许由任务调度入口在任务负责人校验之后调用。
	 * @param actor 已从受信任的任务定义加载且复核的执行人
	 * @param invocation 同步调用，不得向异步任务传递作用域
	 * @param <T> 调用结果类型
	 * @return 执行结果，正常返回和抛出异常时均自动解除绑定
	 */
	public static <T> T withActor(AuthenticatedIdentity actor, Supplier<T> invocation) {
		if (ACTOR.isBound() || RequestContextHolder.getRequestAttributes() != null
				|| SecurityContextHolder.getContext().getAuthentication() != null)
			return invocation.get();
		return ScopedValue.where(ACTOR, actor).call(invocation::get);
	}

	/**
	 * @return 无在线身份时当前调用的后台执行人，其他情况为空
	 */
	public static AuthenticatedIdentity current() {
		if (RequestContextHolder.getRequestAttributes() != null
				|| SecurityContextHolder.getContext().getAuthentication() != null)
			return null;
		return ACTOR.isBound() ? ACTOR.get() : null;
	}

}
