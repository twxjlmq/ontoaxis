package io.ontoaxis.object.dto;

/**
 * 图投影事件。关联时间按 PostgreSQL 的微秒精度保留。
 *
 * @param position 范围内的事件标识
 * @param id 业务实例标识
 * @param type 类型标识
 * @param version 业务版本
 * @param source 关系起点，对象事件为空
 * @param target 关系终点，对象事件为空
 * @param validFrom 关联生效时间，对象事件为空
 * @param deleted 对象删除事件标记，历史边保留原区间
 * @param validTo 关联失效时间，可空
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphEventDTO(long position, String id, String type, long version, String source, String target,
		Long validFrom, Long validTo, boolean deleted) {
}
