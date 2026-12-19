package io.ontoaxis.core.dto;

/**
 * 已记录的上游执行位置，仅供服务端事件延续，不接受浏览器传入。
 *
 * @param traceId 所属链路
 * @param spanId 当前执行段
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionParentDTO(String traceId, String spanId) {
}
