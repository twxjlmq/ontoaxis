package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 对象集合定义。
 *
 * @param summary 集合版本与名称
 * @param query 当前可用条件，固定清单在读取时转换为显式成员条件
 * @param ids 固定成员，动态集合为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record SavedObjectSetDTO(ObjectSetSummaryDTO summary, ObjectQueryDTO query, List<String> ids) {
}
