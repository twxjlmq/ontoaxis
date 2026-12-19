package io.ontoaxis.aip.enums;

/**
 * 允许调用的助手工具类别。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum AgentToolKind {

	/** 查询对象。 */
	OBJECT,

	/** 查询关系。 */
	LINK,

	/** 执行函数。 */
	FUNCTION,

	/** 检索函数。 */
	CONTEXT_FUNCTION,

	/** 建议动作。 */
	ACTION,

	/** 修改应用状态。 */
	STATE,

	/** 追问。 */
	CLARIFY

}
