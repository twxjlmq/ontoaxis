package io.ontoaxis.object.dto;

/**
 * 经 PG 核验的路径节点。
 *
 * @param id 对象标识
 * @param typeId 对象类型标识
 * @param title 当前可见标题
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphNodeDTO(String id, String typeId, String title) {
}
