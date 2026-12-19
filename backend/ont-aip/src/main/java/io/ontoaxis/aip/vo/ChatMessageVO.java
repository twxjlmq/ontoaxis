package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.ChatMessageDTO;
import io.ontoaxis.aip.enums.ChatStatus;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "单轮问答")
public record ChatMessageVO(@Schema(description = "消息标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "本轮问题", requiredMode = Schema.RequiredMode.REQUIRED) String question,
		@Schema(description = "回复", requiredMode = Schema.RequiredMode.REQUIRED) String answer,
		@Schema(description = "模型名称", requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@Schema(description = "回复来源或不可用状态", implementation = ChatStatus.class,
				requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "知识依据", requiredMode = Schema.RequiredMode.REQUIRED) List<ChatCitationVO> citations,
		@Schema(description = "消息记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param item 服务返回的单轮问答
	 * @return 接口视图
	 */
	public static ChatMessageVO from(ChatMessageDTO item) {
		return new ChatMessageVO(item.id(), item.question(), item.answer(), item.model(), item.status(),
				item.citations().stream().map(ChatCitationVO::from).toList(), item.audit());
	}

	@Override
	public String toString() {
		return "ChatMessageVO[redacted]";
	}
}
