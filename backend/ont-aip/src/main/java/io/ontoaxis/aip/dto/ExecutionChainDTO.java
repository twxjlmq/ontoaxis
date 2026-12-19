package io.ontoaxis.aip.dto;

import java.time.Instant;

/**
 * 按可见执行段汇总的一次调用链
 *
 * @param traceId 链路标识
 * @param startedAt 开始时间
 * @param elapsedMs 起止间隔毫秒
 * @param status 执行状态
 * @param spanCount 执行段数
 * @param failures 失败段数
 * @param root 首个可见调用
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionChainDTO(String traceId, Instant startedAt, long elapsedMs, String status, int spanCount,
		int failures, ExecutionSpanDTO root) {
}
