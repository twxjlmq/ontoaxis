package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 一次调用链的授权时间线
 *
 * @param traceId 链路标识
 * @param spans 调用段
 * @param truncated 是否达到段数上限
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionTraceDTO(String traceId, List<ExecutionSpanDTO> spans, boolean truncated) {
}
