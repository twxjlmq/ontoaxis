package io.ontoaxis.logic.enums;

/**
 * 函数接口与步骤结果的确定性值类型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum LogicValueType {

	/** 文本。 */
	STRING,
	/** 十进制数。 */
	NUMBER,
	/** 布尔值。 */
	BOOLEAN,
	/** 日期。 */
	DATE,
	/** 数值集合。 */
	NUMBER_LIST,
	/** 文本集合。 */
	STRING_LIST,
	/** 横轴键与数值的二维聚合结果。 */
	AGGREGATION_2D,
	/** 横轴键、分段键与数值的三维聚合结果。 */
	AGGREGATION_3D

}
