package io.ontoaxis.aip.dto;

import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 单轮问答。
 *
 * @param id 消息标识
 * @param question 本轮问题
 * @param answer 回复
 * @param model 模型名称
 * @param status 回复来源或不可用状态
 * @param citations 知识依据
 * @param audit 消息记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatMessageDTO(String id, String question, String answer, String model, String status,
		List<ChatCitationDTO> citations, RecordAuditDTO audit) {

	/** 固定当前轮次数据。 */
	public ChatMessageDTO {
		citations = List.copyOf(citations);
	}

	@Override
	public String toString() {
		return "ChatMessageDTO[redacted]";
	}
}
