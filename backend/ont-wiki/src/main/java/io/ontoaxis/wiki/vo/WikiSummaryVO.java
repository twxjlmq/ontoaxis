package io.ontoaxis.wiki.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.wiki.dto.WikiSummaryDTO;
import io.ontoaxis.wiki.enums.WikiCategory;
import io.ontoaxis.wiki.enums.WikiStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 知识摘要。
 *
 * @param id 词条标识
 * @param title 词条标题
 * @param topic 目录主题
 * @param category 知识类别
 * @param status 词条状态
 * @param version 工作版本
 * @param release 发布序号
 * @param comment 最近处理意见
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "知识摘要")
public record WikiSummaryVO(@Schema(description = "词条标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "词条标题", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "目录主题", requiredMode = Schema.RequiredMode.REQUIRED) String topic,
		@Schema(description = "知识类别", implementation = WikiCategory.class,
				requiredMode = Schema.RequiredMode.REQUIRED) String category,
		@Schema(description = "词条状态", implementation = WikiStatus.class,
				requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "工作版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "发布序号", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "最近处理意见", requiredMode = Schema.RequiredMode.REQUIRED) String comment,
		@Schema(description = "审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param item 服务返回的知识摘要
	 * @return 接口视图
	 */
	public static WikiSummaryVO from(WikiSummaryDTO item) {
		return new WikiSummaryVO(item.id(), item.title(), item.topic(), item.category(), item.status(), item.version(),
				item.release(), item.comment(), item.audit());
	}
}
