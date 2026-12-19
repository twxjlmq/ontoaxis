package io.ontoaxis.core.trace;

import io.ontoaxis.core.service.ExecutionRecorder;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.dto.ExecutionStartDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.stereotype.Component;

/**
 * 在有界的同步调用栈中传递追踪位置。异步消费者只能携带已持久化的标识，记录端再次核对主体。 记录失败时仍仅执行一次业务操作，绝不重试业务或替换业务异常。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class ExecutionTracer {

	private static final SafeLogger LOG = SafeLogger.getLogger(ExecutionTracer.class);

	private static final ScopedValue<Frame> CURRENT = ScopedValue.newInstance();

	private final ExecutionRecorder recorder;

	/**
	 * @param recorders 装配的观测模块，单独运行其他模块时可为空
	 */
	public ExecutionTracer(List<ExecutionRecorder> recorders) {
		this.recorder = recorders.isEmpty() ? null : recorders.getFirst();
	}

	/**
	 * @param actor 当前执行人
	 * @return 同主体正在执行的节点，未记录时为空
	 */
	public static ExecutionParentDTO current(AuthenticatedIdentity actor) {
		Frame frame = CURRENT.isBound() ? CURRENT.get() : null;
		if (frame == null || actor == null)
			return null;
		var owner = frame.start.actor();
		return owner.issuer().equals(actor.issuer()) && owner.subject().equals(actor.subject()) ? frame.position : null;
	}

	/**
	 * @param code 业务以结果返回失败时的固定错误码
	 */
	public static void failed(String code) {
		if (CURRENT.isBound())
			CURRENT.get().error = code != null && code.matches("[A-Z0-9_]{1,96}") ? code : "EXECUTION_ERROR";
	}

	/**
	 * @param model 模型标识
	 * @param work 一次实际调用
	 * @param <T> 返回类型
	 * @return 原始结果
	 */
	public static <T> T model(String model, Supplier<T> work) {
		if (!CURRENT.isBound() || CURRENT.get().position == null)
			return work.get();
		var frame = CURRENT.get();
		var root = frame.start;
		ExecutionStartDTO start = new ExecutionStartDTO(root.actor(), "MODEL", root.resourceId(), root.release(),
				root.requestId(), model, frame.position);
		return frame.tracer.recordExecution(start, work);
	}

	/**
	 * @param actor 执行人
	 * @param kind 资源类别
	 * @param resourceId 资源标识
	 * @param release 版本
	 * @param requestId 业务请求
	 * @param work 已授权业务
	 * @param <T> 返回类型
	 * @return 原始结果
	 */
	public <T> T call(AuthenticatedIdentity actor, String kind, String resourceId, long release, String requestId,
			Supplier<T> work) {
		ExecutionParentDTO parent = current(actor);
		return call(actor, kind, resourceId, release, requestId, parent, work);
	}

	/**
	 * @param actor 执行人
	 * @param kind 资源类别
	 * @param resourceId 资源标识
	 * @param release 版本
	 * @param requestId 业务请求
	 * @param parent 已保存的上游
	 * @param work 已授权业务
	 * @param <T> 返回类型
	 * @return 原始结果
	 */
	public <T> T call(AuthenticatedIdentity actor, String kind, String resourceId, long release, String requestId,
			ExecutionParentDTO parent, Supplier<T> work) {
		String businessId = requestId == null ? "" : requestId;
		ExecutionStartDTO start = new ExecutionStartDTO(actor, kind, resourceId, release, businessId, "", parent);
		return recordExecution(start, work);
	}

	/**
	 * @param actor 执行人
	 * @param ruleId 规则标识
	 * @param release 版本
	 * @param runId 自动化运行标识
	 * @param parent 触发事件来源
	 * @param work 处理本次领取
	 * @param <T> 返回类型
	 * @return 原始结果
	 */
	public <T> T resume(AuthenticatedIdentity actor, String ruleId, long release, String runId,
			ExecutionParentDTO parent, Supplier<T> work) {
		return call(actor, "AUTOMATION", ruleId, release, runId, parent, work);
	}

	private <T> T recordExecution(ExecutionStartDTO start, Supplier<T> work) {
		if (this.recorder == null)
			return work.get();
		ExecutionParentDTO position;
		try {
			position = this.recorder.start(start);
		}
		catch (RuntimeException error) {
			LOG.warn("无法开始记录调用 kind={} cause={}", start.kind(), error);
			return ScopedValue.where(CURRENT, new Frame(this, start, null)).call(work::get);
		}
		Frame frame = new Frame(this, start, position);
		long begin = System.nanoTime();
		try {
			return ScopedValue.where(CURRENT, frame).call(work::get);
		}
		catch (RuntimeException | Error error) {
			frame.error = error instanceof BusinessException business ? business.code() : "EXECUTION_ERROR";
			throw error;
		}
		finally {
			try {
				long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - begin);
				this.recorder.finish(start, position, elapsedMs, frame.error, frame.inputTokens, frame.outputTokens);
			}
			catch (RuntimeException error) {
				LOG.warn("无法结束执行段 span={} cause={}", position.spanId(), error);
			}
		}
	}

	/**
	 * 记录模型实际响应，用量缺失时保留未知。
	 * @param input 输入 Token
	 * @param output 输出 Token
	 */
	public static void usage(Integer input, Integer output) {
		if (CURRENT.isBound() && "MODEL".equals(CURRENT.get().start.kind())) {
			CURRENT.get().inputTokens = input;
			CURRENT.get().outputTokens = output;
		}
	}

	private static final class Frame {

		private final ExecutionTracer tracer;

		private final ExecutionStartDTO start;

		private final ExecutionParentDTO position;

		private String error = "";

		private Integer inputTokens;

		private Integer outputTokens;

		private Frame(ExecutionTracer tracer, ExecutionStartDTO start, ExecutionParentDTO position) {
			this.tracer = tracer;
			this.start = start;
			this.position = position;
		}

	}

}
