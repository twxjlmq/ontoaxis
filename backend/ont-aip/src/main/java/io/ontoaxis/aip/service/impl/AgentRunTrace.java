package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;

import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.trace.ExecutionTracer;

/**
 * 记录一次助手或 AI 函数调用内的同步操作。以单调时钟计算偏移，按开始顺序保留父子关系。
 * <p>
 * 只接收已配置的名称、形参和安全摘要。原始上下文、工具入参和模型正文不进入轨迹。 子段异常原样上抛，已开始的所有父段都标记为失败，再随原运行记录一起提交。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AgentRunTrace {

	private static final ScopedValue<AgentRunTrace> ASSISTANT = ScopedValue.newInstance();

	private final long origin = System.nanoTime();

	private final List<Span> spans = new ArrayList<>();

	private Span current;

	/**
	 * @return AI 函数预留的独立子轨迹，普通助手调用则创建新轨迹
	 */
	static AgentRunTrace assistant() {
		return ASSISTANT.isBound() ? ASSISTANT.get() : new AgentRunTrace();
	}

	/**
	 * 助手以自己的时钟与段编号独立保存。同步返回或抛错后在父调用中重排编号及偏移， 不二次查询助手运行表，也不将业务原文复制到函数历史。
	 * @param call 已授权的助手函数调用
	 * @return 当次答复
	 */
	String invokeAssistant(Supplier<String> call) {
		AgentRunTrace child = new AgentRunTrace();
		try {
			return ScopedValue.where(ASSISTANT, child).call(call::get);
		}
		finally {
			int base = this.spans.size();
			long offset = TimeUnit.NANOSECONDS.toMillis(child.origin - this.origin);
			for (Span source : child.spans) {
				int parentId = source.parentId == 0 ? this.current.id : base + source.parentId;
				// 函数历史的读者可能已无助手访问权限，仅复制阶段、耗时、计量与受控错误码。
				Span copy = new Span(base + source.id, parentId, source.kind, "助手 · " + source.kind,
						offset + source.startMs);
				copy.errorCode = source.errorCode;
				copy.elapsedMs = source.elapsedMs;
				copy.inputTokens = source.inputTokens;
				copy.outputTokens = source.outputTokens;
				this.spans.add(copy);
			}
		}
	}

	/**
	 * 运行一个同步阶段，失败时也记录实际耗时。
	 * @param kind 稳定类型
	 * @param name 已校验的操作名
	 * @param operation 操作及摘要采集
	 * @param <T> 业务返回值类型
	 * @return 原操作的返回值
	 */
	<T> T call(String kind, String name, Function<Span, T> operation) {
		Span parent = this.current;
		Span span = new Span(this.spans.size() + 1, parent == null ? 0 : parent.id, kind, name,
				parent == null ? 0 : elapsed());
		this.spans.add(span);
		this.current = span;
		try {
			return "MODEL".equals(kind) ? ExecutionTracer.model(name, () -> operation.apply(span))
					: operation.apply(span);
		}
		catch (RuntimeException failure) {
			span.errorCode = code(failure);
			throw failure;
		}
		finally {
			span.elapsedMs = elapsed() - span.startMs;
			this.current = parent;
		}
	}

	/**
	 * 仅采集实际模型响应中的计量，未提供时保持为空。
	 * @param inputTokens 输入用量
	 * @param outputTokens 输出用量
	 */
	void usage(Integer inputTokens, Integer outputTokens) {
		if (this.current != null && ("MODEL".equals(this.current.kind) || "JUDGE".equals(this.current.kind))) {
			ExecutionTracer.usage(inputTokens, outputTokens);
			this.current.inputTokens = inputTokens;
			this.current.outputTokens = outputTokens;
		}
	}

	/**
	 * @return 按开始顺序排列的不可变快照
	 */
	List<AgentSpanDTO> snapshot() {
		return this.spans.stream().map(Span::snapshot).toList();
	}

	/**
	 * 成功交付的数据库更新也可能因过期或冲突回滚，失败补偿时按实际结果覆盖根段。
	 * @param failure 原始异常，只取内部错误码
	 * @return 供关联日志使用的内部错误码
	 */
	String failed(RuntimeException failure) {
		Span root = this.spans.getFirst();
		root.errorCode = code(failure);
		root.elapsedMs = elapsed();
		root.output = "";
		return root.errorCode;
	}

	/**
	 * @param failure 失败原因
	 * @return 内部业务码或统一系统错误，不传递异常内容
	 */
	private String code(RuntimeException failure) {
		if (failure instanceof BusinessException business && business.code() != null
				&& business.code().matches("[A-Z][A-Z0-9_]{0,79}"))
			return business.code();
		return "AI_LOGIC".equals(this.spans.getFirst().kind) ? "AI_LOGIC_INTERNAL" : "AGENT_INTERNAL";
	}

	/**
	 * @return 相对请求开始时间的毫秒偏移
	 */
	long elapsed() {
		return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - this.origin);
	}

	/**
	 * 单段的临时计时与受控摘要，仅由本轮调用栈更新。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static final class Span {

		private final int id;

		private final int parentId;

		private final String kind;

		private final String name;

		private final long startMs;

		private long elapsedMs;

		private String errorCode = "";

		private Integer inputTokens;

		private Integer outputTokens;

		List<String> inputs = List.of();

		String output = "";

		int page;

		/**
		 * @param id 本次请求内的段序号
		 * @param parentId 父段序号
		 * @param kind 阶段类型
		 * @param name 已校验的名称
		 * @param startMs 段起点
		 */
		private Span(int id, int parentId, String kind, String name, long startMs) {
			this.id = id;
			this.parentId = parentId;
			this.kind = kind;
			this.name = name;
			this.startMs = startMs;
		}

		/**
		 * @return 本段可持久化的信息
		 */
		private AgentSpanDTO snapshot() {
			return new AgentSpanDTO(this.id, this.parentId, this.kind, this.name, this.startMs, this.elapsedMs,
					this.errorCode.isEmpty() ? "SUCCEEDED" : "FAILED", this.errorCode, this.inputs, this.output,
					this.page, this.inputTokens, this.outputTokens);
		}

	}

}
