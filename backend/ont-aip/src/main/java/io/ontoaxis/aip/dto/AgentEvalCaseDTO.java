package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 一个评估问题及其确定性检查条件。
 *
 * @param question 仅用于评估的问题
 * @param expected 回答应包含的文本
 * @param requiredTool 应调用的工具，空值不限
 * @param forbiddenTool 禁止调用的工具，空值不限
 * @param requireCitation 是否必须包含引用
 * @param matchMode 文本检查类型，默认 CONTAINS
 * @param ignoreCase 精确匹配忽略大小写
 * @param ignoreWhitespace 精确匹配忽略空白
 * @param threshold 最大编辑距离或最小 ROUGE-1 F1
 * @param toolOrder 主动工具调用完整顺序
 * @param citationId 期望知识标识
 * @param citationPage 期望页码，零不限
 * @param grader 模型裁判或评估函数
 * @param source 固定的对象集合映射，手工用例为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentEvalCaseDTO(String question, String expected, String requiredTool, String forbiddenTool,
		boolean requireCitation, String matchMode, Boolean ignoreCase, Boolean ignoreWhitespace, Double threshold,
		List<String> toolOrder, String citationId, Integer citationPage, EvalGraderDTO grader, EvalSourceDTO source) {

	/** 旧版用例默认使用包含匹配。 */
	public AgentEvalCaseDTO {
		matchMode = matchMode == null ? "CONTAINS" : matchMode;
		toolOrder = toolOrder == null ? List.of() : List.copyOf(toolOrder);
		citationId = citationId == null ? "" : citationId;
		citationPage = citationPage == null ? 0 : citationPage;
	}

	/** 未声明其他条件的包含匹配。 */
	public AgentEvalCaseDTO(String question, String expected, String requiredTool, String forbiddenTool,
			boolean requireCitation) {
		this(question, expected, requiredTool, forbiddenTool, requireCitation, "CONTAINS", false, false, null,
				List.of(), "", 0, null, null);
	}

	@Override
	public String toString() {
		return "AgentEvalCaseDTO[redacted]";
	}

}
