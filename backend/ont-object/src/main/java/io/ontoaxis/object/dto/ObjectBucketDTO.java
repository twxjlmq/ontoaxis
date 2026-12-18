package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 一个分组的聚合结果。
 *
 * @param keys 各维度值，空串表示无值
 * @param value 精确十进制结果，无有效数值时为空串
 * @param count 分组对象数量
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectBucketDTO(List<String> keys, String value, long count) {
}
