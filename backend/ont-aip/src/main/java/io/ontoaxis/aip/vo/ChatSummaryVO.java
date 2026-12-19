package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.ChatSummaryDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 个人会话。
 *
 * @param id 会话标识
 * @param title 标题
 * @param version 工作版本
 * @param audit 创建与更新记录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "个人会话")
public record ChatSummaryVO(@Schema(description = "会话标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "标题", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "工作版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "创建与更新记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param item 服务返回的个人会话
	 * @return 接口视图
	 */
	public static ChatSummaryVO from(ChatSummaryDTO item) {
		return new ChatSummaryVO(item.id(), item.title(), item.version(), item.audit());
	}
}
