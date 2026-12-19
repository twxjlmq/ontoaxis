package io.ontoaxis.core.dto;

/**
 * 对象事件的静态生产或订阅声明，不包含条件值及实例数据。
 *
 * @param typeId 对象类型
 * @param kind 事件种类
 * @param field 触发条件字段，无条件时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageEventDTO(String typeId, String kind, String field) {
}
