package io.ontoaxis.dataset.dto;

/**
 * 向对象映射暴露按输出顺序排列的字段类型与单位，不包含查询文本及参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetColumnDTO(String name, String type, String unit) {
}
