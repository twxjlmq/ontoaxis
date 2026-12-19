package io.ontoaxis.aip.dto;

import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 单个AI 函数的评估集及近期执行历史。
 *
 * @param version 评估集版本，未保存为零
 * @param release 设定用例时的发布版
 * @param name 评估集名称
 * @param cases 当前版本用例
 * @param runs 近期评估记录，包含旧评估集版本的度量
 * @param audit 保存人的审计信息，未保存为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record AiLogicEvalDTO(long version, long release, String name, List<AiLogicEvalCaseDTO> cases,
		List<AgentEvalRunDTO> runs, RecordAuditDTO audit) {

	/** 固定本次读取的评估集及运行历史。 */
	public AiLogicEvalDTO {
		cases = List.copyOf(cases);
		runs = List.copyOf(runs);
	}

	/** 用于尚无持久化审计信息的评估集。 */
	public AiLogicEvalDTO(long version, long release, String name, List<AiLogicEvalCaseDTO> cases,
			List<AgentEvalRunDTO> runs) {
		this(version, release, name, cases, runs, null);
	}

	@Override
	public String toString() {
		return "AiLogicEvalDTO[version=" + version + "]";
	}

}
