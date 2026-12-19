package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.aip.dto.EvalParameterDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/**
 * 评估记录
 *
 * @param id 评估记录标识
 * @param version 评估集版本
 * @param release 目标发布版本
 * @param startedAt 开始时间
 * @param pricePerCall 估算单价
 * @param results 按用例顺序排列的检查结果
 * @param fullSuite 完整运行
 * @param experimentId 所属实验
 * @param variant 组合摘要
 * @param parameters 实验参数摘要，旧记录为空列表
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "评估记录")
public record AgentEvalRunVO(@Schema(description = "评估记录标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "评估集版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "目标发布版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "开始时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "估算单价", requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal pricePerCall,
		@Schema(description = "按用例顺序排列的检查结果",
				requiredMode = Schema.RequiredMode.REQUIRED) List<AgentEvalResultVO> results,
		@Schema(description = "完整套件运行") boolean fullSuite, @Schema(description = "实验标识") String experimentId,
		@Schema(description = "参数组合") String variant, @Schema(description = "实验参数摘要") List<EvalParameterDTO> parameters,
		@Schema(description = "审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {
	/**
	 * @param item 评估记录
	 * @return 接口视图
	 */
	public static AgentEvalRunVO from(AgentEvalRunDTO item) {
		return new AgentEvalRunVO(item.id(), item.version(), item.release(), item.startedAt(), item.pricePerCall(),
				item.results().stream().map(AgentEvalResultVO::from).toList(), item.fullSuite(), item.experimentId(),
				item.variant(), item.parameters(), item.audit());
	}

	@Override
	public String toString() {
		return "AgentEval[redacted]";
	}
}
