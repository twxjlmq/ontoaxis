package io.ontoaxis.aip.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 同一评估集版本针对指定助手发布版本的一次运行。
 *
 * @param id 执行标识
 * @param version 评估集版本
 * @param release 助手发布版本
 * @param startedAt 实际开始时间
 * @param pricePerCall 每次模型调用的估算单价
 * @param results 按用例顺序排列的检查结果
 * @param fullSuite 完整运行
 * @param experimentId 所属实验
 * @param variant 组合摘要
 * @param parameters 实验参数摘要，旧记录为空列表
 * @param audit 写入后返回的审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentEvalRunDTO(String id, long version, long release, Instant startedAt, BigDecimal pricePerCall,
		List<AgentEvalResultDTO> results, boolean fullSuite, String experimentId, String variant,
		List<EvalParameterDTO> parameters, RecordAuditDTO audit) {

	/** 将本次的结果与执行期间的可变集合分离。 */
	public AgentEvalRunDTO {
		results = List.copyOf(results);
		parameters = List.copyOf(parameters);
	}

	/** 提交结果时由仓储记录可信执行人。 */
	public AgentEvalRunDTO(String id, long version, long release, Instant startedAt, BigDecimal pricePerCall,
			List<AgentEvalResultDTO> results, boolean fullSuite) {
		this(id, version, release, startedAt, pricePerCall, results, fullSuite, null, null, List.of(), null);
	}

}
