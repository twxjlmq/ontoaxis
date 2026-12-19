package io.ontoaxis.logic.enums;

/**
 * 函数可接收的外部参数类型。聚合仅由受控运算产生，不作为输入或常量。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum LogicInputType {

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
	/** 指定发布类型下具备读取权限的对象集合。 */
	OBJECT_SET

}
