package io.ontoaxis.aip.dto;

/**
 * 从一个可见端点获得的相邻对象。
 *
 * @param linkId 关联实例标识
 * @param linkVersion 关联实例版本
 * @param typeId 对端类型
 * @param object 经过授权的对端实例
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpLinkedObjectDTO(String linkId, long linkVersion, String typeId, McpObjectDTO object) {
}
