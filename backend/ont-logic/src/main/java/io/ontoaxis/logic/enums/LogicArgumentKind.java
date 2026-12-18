package io.ontoaxis.logic.enums;

/**
 * 函数块入参为具名引用或对应类型常量。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum LogicArgumentKind {

	/** 输入或前序函数块引用。 */
	REF,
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
	STRING_LIST

}
