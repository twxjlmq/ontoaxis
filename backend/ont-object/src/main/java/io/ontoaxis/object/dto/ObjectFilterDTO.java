package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 单个对象属性筛选条件。
 *
 * @param property 筛选属性编码
 * @param operator 属性比较方式
 * @param value 比较值，空值判断时为空串
 * @param values 字符串多选匹配值，其他比较方式省略
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectFilterDTO(String property, String operator, String value, List<String> values) {
	/**
	 * 构造不带多选值的单值属性条件。
	 * @param property 筛选属性编码
	 * @param operator 属性比较方式
	 * @param value 单个比较值
	 */
	public ObjectFilterDTO(String property, String operator, String value) {
		this(property, operator, value, null);
	}
}
