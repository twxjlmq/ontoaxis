package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 个人会话与对话记录。
 *
 * @param summary 会话摘要
 * @param messages 对话记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatDetailDTO(ChatSummaryDTO summary, List<ChatMessageDTO> messages) {

	/** 固定当前轮次数据。 */
	public ChatDetailDTO {
		messages = List.copyOf(messages);
	}

	@Override
	public String toString() {
		return "ChatDetailDTO[redacted]";
	}
}
