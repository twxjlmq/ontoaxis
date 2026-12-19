package io.ontoaxis.logic.enums;

/**
 * 允许执行的内置计算规则和参数个数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum LogicOperator {

	/** 取值。 */
	VALUE(1),
	/** 加。 */
	ADD(2),
	/** 减。 */
	SUBTRACT(2),
	/** 乘。 */
	MULTIPLY(2),
	/** 除。 */
	DIVIDE(2),
	/** 最小值。 */
	MIN(2),
	/** 最大值。 */
	MAX(2),
	/** 四舍五入。 */
	ROUND(2),
	/** 两个日期相隔天数。 */
	DAYS_BETWEEN(2),
	/** 日期增加天数。 */
	ADD_DAYS(2),
	/** 等于。 */
	EQ(2),
	/** 大于。 */
	GT(2),
	/** 大于等于。 */
	GTE(2),
	/** 小于。 */
	LT(2),
	/** 小于等于。 */
	LTE(2),
	/** 逻辑与。 */
	AND(2),
	/** 逻辑或。 */
	OR(2),
	/** 逻辑非。 */
	NOT(1),
	/** 根据条件选取结果。 */
	IF(3),
	/** 拼接文本。 */
	CONCAT(2),
	/** 大写。 */
	UPPER(1),
	/** 小写。 */
	LOWER(1),
	/** 去除首尾空白。 */
	TRIM(1),
	/** 保留大于阈值的数。 */
	FILTER_GT(2),
	/** 保留大于等于阈值的数。 */
	FILTER_GTE(2),
	/** 保留小于阈值的数。 */
	FILTER_LT(2),
	/** 保留小于等于阈值的数。 */
	FILTER_LTE(2),
	/** 保留相等项。 */
	FILTER_EQ(2),
	/** 元素数。 */
	COUNT(1),
	/** 求和。 */
	SUM(1),
	/** 平均数。 */
	AVERAGE(1),
	/** 将数值追加到已有数值集合，便于汇集前序计算结果。 */
	APPEND_NUMBER(2),
	/** 按顺序组合横轴键和数值。 */
	AGGREGATE_2D(2),
	/** 按顺序组合横轴键、分段键和数值。 */
	AGGREGATE_3D(3),
	/** 统计筛选后对象的总数。 */
	SET_COUNT(1),
	/** 对完整集合分组聚合。 */
	SET_AGGREGATE_2D(4),
	/** 对完整集合分组并按第二属性分段聚合。 */
	SET_AGGREGATE_3D(5);

	private final int arity;

	/**
	 * @param arity 必须提供的参数个数
	 */
	LogicOperator(int arity) {
		this.arity = arity;
	}

	/**
	 * @return 该规则允许的参数个数
	 */
	public int arity() {
		return this.arity;
	}

}
