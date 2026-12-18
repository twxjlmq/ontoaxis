package io.ontoaxis.object.dto;

/**
 * 单个对象属性筛选条件。
 *
 * @param property 筛选属性编码
 * @param operator 属性比较方式
 * @param value 比较值，空值判断时为空串
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectFilterDTO(String property, String operator, String value) {
}
