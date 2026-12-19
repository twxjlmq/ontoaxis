package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.ChatDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 个人会话与对话记录。
 *
 * @param summary 会话摘要
 * @param messages 对话记录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "个人会话与对话记录")
public record ChatDetailVO(
		@Schema(description = "会话摘要", requiredMode = Schema.RequiredMode.REQUIRED) ChatSummaryVO summary,
		@Schema(description = "对话记录", requiredMode = Schema.RequiredMode.REQUIRED) List<ChatMessageVO> messages) {

	/**
	 * @param item 服务返回的个人会话与对话记录
	 * @return 接口视图
	 */
	public static ChatDetailVO from(ChatDetailDTO item) {
		return new ChatDetailVO(ChatSummaryVO.from(item.summary()),
				item.messages().stream().map(ChatMessageVO::from).toList());
	}

	@Override
	public String toString() {
		return "ChatDetailVO[redacted]";
	}
}
