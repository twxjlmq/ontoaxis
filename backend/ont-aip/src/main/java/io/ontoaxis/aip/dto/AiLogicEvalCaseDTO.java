package io.ontoaxis.aip.dto;

import java.util.Map;

/**
 * 固定输入与单个评估目标，空块名代表最终输出。
 *
 * @param name 用例名称
 * @param inputs 函数输入
 * @param block 要检查的步骤名
 * @param expected 预期输出或正则
 * @param matchMode 匹配方式
 * @param ignoreCase 精确匹配忽略大小写
 * @param ignoreWhitespace 精确匹配忽略空白
 * @param threshold 距离上限或 F1 下限
 * @param grader 模型裁判或评估函数
 * @param source 固定的对象集合映射，手工用例为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record AiLogicEvalCaseDTO(String name, Map<String, String> inputs, String block, String expected,
		String matchMode, Boolean ignoreCase, Boolean ignoreWhitespace, Double threshold, EvalGraderDTO grader,
		EvalSourceDTO source) {
	/** 固定输入快照。 */
	public AiLogicEvalCaseDTO {
		inputs = Map.copyOf(inputs);
		block = block == null ? "" : block;
		matchMode = matchMode == null ? "EXACT" : matchMode;
	}

	@Override
	public String toString() {
		return "AiLogicEvalCaseDTO[redacted]";
	}
}
