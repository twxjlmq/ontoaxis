package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentEvalDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 助手评估集
 *
 * @param version 评估集版本
 * @param name 评估集名称
 * @param cases 当前测试用例
 * @param runs 最近的评估记录
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "助手评估集")
public record AgentEvalVO(@Schema(description = "评估集版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "评估集名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "当前测试用例", requiredMode = Schema.RequiredMode.REQUIRED) List<AgentEvalCaseVO> cases,
		@Schema(description = "最近的评估记录", requiredMode = Schema.RequiredMode.REQUIRED) List<AgentEvalRunVO> runs,
		@Schema(description = "保存后返回的审计信息", requiredMode = Schema.RequiredMode.NOT_REQUIRED) RecordAuditDTO audit) {
	/**
	 * @param item 助手评估集
	 * @return 接口视图
	 */
	public static AgentEvalVO from(AgentEvalDTO item) {
		return new AgentEvalVO(item.version(), item.name(), item.cases().stream().map(AgentEvalCaseVO::from).toList(),
				item.runs().stream().map(AgentEvalRunVO::from).toList(), item.audit());
	}

	@Override
	public String toString() {
		return "AgentEval[redacted]";
	}
}
