package io.ontoaxis.aip.dto;

import java.time.Instant;

/**
 * 服务执行日志事件
 *
 * @param traceId 链路标识
 * @param span 所属执行段
 * @param at 事件时间
 * @param level 日志级别
 * @param event 事件类型
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionLogDTO(String traceId, ExecutionSpanDTO span, Instant at, String level, String event) {
}
