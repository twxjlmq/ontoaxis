package io.ontoaxis.wiki.dto;

/**
 * 本体或函数引用。
 *
 * @param kind 引用类别
 * @param refId 目标标识
 * @param property 属性编码，非属性引用传空串
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiReferenceDTO(String kind, String refId, String property) {
}
