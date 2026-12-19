package io.ontoaxis.aip.dto;

import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 已保存的单轮问答。
 *
 * @param id 消息标识
 * @param question 本轮问题
 * @param answer 模型回复
 * @param model 模型名称
 * @param references 所用知识
 * @param audit 创建记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatTurnDTO(String id, String question, String answer, String model, List<ChatReferenceDTO> references,
		RecordAuditDTO audit) {

	/** 固定当前轮次数据。 */
	public ChatTurnDTO {
		references = List.copyOf(references);
	}

	@Override
	public String toString() {
		return "ChatTurnDTO[redacted]";
	}
}
