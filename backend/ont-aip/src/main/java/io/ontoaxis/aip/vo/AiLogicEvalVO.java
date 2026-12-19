package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AiLogicEvalDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * AI 函数评估集
 *
 * @param version 评估集版本
 * @param release 设定用例时的发布版
 * @param name 评估集名称
 * @param cases 当前测试用例
 * @param runs 最近的评估记录
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数评估集")
public record AiLogicEvalVO(@Schema(description = "评估集版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "评估目标发布版", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "评估集名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "当前测试用例", requiredMode = Schema.RequiredMode.REQUIRED) List<AiLogicEvalCaseVO> cases,
		@Schema(description = "最近的评估记录", requiredMode = Schema.RequiredMode.REQUIRED) List<AgentEvalRunVO> runs,
		@Schema(description = "保存后返回的审计信息", requiredMode = Schema.RequiredMode.NOT_REQUIRED) RecordAuditDTO audit) {
	/**
	 * @param item AI 函数评估集
	 * @return 接口视图
	 */
	public static AiLogicEvalVO from(AiLogicEvalDTO item) {
		return new AiLogicEvalVO(item.version(), item.release(), item.name(),
				item.cases().stream().map(AiLogicEvalCaseVO::from).toList(),
				item.runs().stream().map(AgentEvalRunVO::from).toList(), item.audit());
	}

	@Override
	public String toString() {
		return "AiLogicEval[redacted]";
	}
}
