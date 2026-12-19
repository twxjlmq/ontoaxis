package io.ontoaxis.aip.enums;

/**
 * AI 函数步骤类型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum AiLogicBlockKind {

	/** 使用模型。 */
	LLM,
	/** 调用助手函数。 */
	AGENT,
	/** 检索知识。 */
	WIKI,
	/** 执行函数。 */
	FUNCTION,
	/** 创建变量。 */
	VARIABLE,
	/** 条件选择。 */
	CONDITION,
	/** 模拟执行指定动作。 */
	ACTION,
	/** 读取模拟场景中可见的属性。 */
	OBJECT_READ

}
