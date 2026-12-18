package io.ontoaxis.object.dto;

import java.time.Instant;

/**
 * 实例变更历史。
 *
 * @param kind 实例变化类型
 * @param version 对象版本
 * @param runId 实例最近变更的同步运行标识
 * @param createdAt 事件提交时间
 * @param creator 执行人显示名
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectEventDTO(String kind, long version, String runId, Instant createdAt, String creator) {
}
