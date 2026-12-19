package io.ontoaxis.aip.enums;

/**
 * AI 函数返回类型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum AiLogicOutputType {

	/** 文本。 */
	STRING,
	/** 数字。 */
	NUMBER,
	/** 布尔值。 */
	BOOLEAN,
	/** 结构化输出。 */
	JSON,
	/** 全部拟议本体编辑。 */
	EDITS

}
