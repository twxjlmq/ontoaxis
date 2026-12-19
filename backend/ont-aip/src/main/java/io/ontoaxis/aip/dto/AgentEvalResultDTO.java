package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 单条用例的度量，不含问题、回答、参数及工具返回值。
 *
 * @param status PASSED、FAILED 或 ERROR
 * @param answerMatched 回答含指定文本
 * @param toolsMatched 满足工具调用限制
 * @param citationMatched 满足引用要求
 * @param elapsedMs 用例执行毫秒数
 * @param modelCalls 已知的模型请求次数
 * @param steps 执行步骤的种类
 * @param requestId 助手调用标识
 * @param caseNumber 用例序号，从一开始
 * @param iteration 迭代序号，从一开始
 * @param score 编辑距离或 ROUGE-1 F1
 * @param errorCode 执行失败码
 * @param graderSpan 可选的独立评估器执行段
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentEvalResultDTO(String status, boolean answerMatched, boolean toolsMatched, boolean citationMatched,
		long elapsedMs, int modelCalls, List<String> steps, String requestId, Integer caseNumber, Integer iteration,
		Double score, String errorCode, AgentSpanDTO graderSpan) {

	/** 执行完成后固定步骤序列。 */
	public AgentEvalResultDTO {
		steps = List.copyOf(steps);
		requestId = requestId == null ? "" : requestId;
		errorCode = errorCode == null ? "" : errorCode;
	}

}
