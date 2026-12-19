package io.ontoaxis.aip.dto;

import java.time.Instant;

/**
 * 按服务与错误码聚合
 *
 * @param kind 服务
 * @param code 错误码
 * @param count 发生次数
 * @param lastAt 最近时间
 * @param traceId 最近的关联链路
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionErrorDTO(String kind, String code, long count, Instant lastAt, String traceId) {
}
