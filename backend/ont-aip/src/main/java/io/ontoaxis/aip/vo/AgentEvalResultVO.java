package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentEvalResultDTO;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 用例判定
 *
 * @param status PASSED、FAILED 或 ERROR
 * @param answerMatched 包含预期文字
 * @param toolsMatched 工具符合要求
 * @param citationMatched 引用符合要求
 * @param elapsedMs 耗时毫秒
 * @param modelCalls 可统计的模型返回次数
 * @param steps 已返回步骤种类
 * @param requestId 目标调用标识
 * @param caseNumber 用例序号，从一开始
 * @param iteration 迭代序号，从一开始
 * @param score 编辑距离或 ROUGE-1 F1
 * @param errorCode 执行失败码
 * @param graderSpan 可选的独立评估器执行段
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "用例判定")
public record AgentEvalResultVO(
		@Schema(description = "PASSED、FAILED 或 ERROR", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "包含预期文字", requiredMode = Schema.RequiredMode.REQUIRED) boolean answerMatched,
		@Schema(description = "工具符合要求", requiredMode = Schema.RequiredMode.REQUIRED) boolean toolsMatched,
		@Schema(description = "引用符合要求", requiredMode = Schema.RequiredMode.REQUIRED) boolean citationMatched,
		@Schema(description = "耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "可统计的模型返回次数", requiredMode = Schema.RequiredMode.REQUIRED) int modelCalls,
		@Schema(description = "已返回步骤种类", requiredMode = Schema.RequiredMode.REQUIRED) List<String> steps,
		@Schema(description = "目标调用标识") String requestId, @Schema(description = "用例序号，从一开始") Integer caseNumber,
		@Schema(description = "迭代序号，从一开始") Integer iteration, @Schema(description = "编辑距离或 ROUGE-1 F1") Double score,
		@Schema(description = "执行失败码") String errorCode,
		@Schema(description = "单独记录模型裁判或评估函数执行") AgentSpanVO graderSpan) {
	/**
	 * @param item 用例判定
	 * @return 接口视图
	 */
	public static AgentEvalResultVO from(AgentEvalResultDTO item) {
		return new AgentEvalResultVO(item.status(), item.answerMatched(), item.toolsMatched(), item.citationMatched(),
				item.elapsedMs(), item.modelCalls(), item.steps(), item.requestId(), item.caseNumber(),
				item.iteration(), item.score(), item.errorCode(),
				item.graderSpan() == null ? null : AgentSpanVO.from(item.graderSpan()));
	}

	@Override
	public String toString() {
		return "AgentEval[redacted]";
	}
}
