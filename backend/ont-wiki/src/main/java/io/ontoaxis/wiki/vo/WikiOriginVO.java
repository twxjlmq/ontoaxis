package io.ontoaxis.wiki.vo;

import java.time.Instant;

import io.ontoaxis.wiki.dto.WikiOriginDTO;
import io.ontoaxis.wiki.enums.WikiSourceKind;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 不可变知识来源。
 *
 * @param kind 来源类别
 * @param sourceId 业务来源标识
 * @param sourceVersion 来源版本
 * @param batchId 提炼批次
 * @param model 模型名称，人工整理为空
 * @param providerVersion 配置版本
 * @param promptVersion 提示词版本
 * @param createdAt 生成时间
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "不可变知识来源")
public record WikiOriginVO(
		@Schema(description = "来源类别", implementation = WikiSourceKind.class,
				requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "业务来源标识", requiredMode = Schema.RequiredMode.REQUIRED) String sourceId,
		@Schema(description = "来源版本", requiredMode = Schema.RequiredMode.REQUIRED) long sourceVersion,
		@Schema(description = "提炼批次", requiredMode = Schema.RequiredMode.REQUIRED) String batchId,
		@Schema(description = "模型名称，人工整理为空", requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@Schema(description = "配置版本", requiredMode = Schema.RequiredMode.REQUIRED) long providerVersion,
		@Schema(description = "提示词版本", requiredMode = Schema.RequiredMode.REQUIRED) int promptVersion,
		@Schema(description = "生成时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt) {

	/**
	 * @param item 来源记录，普通手写词条为空
	 * @return 隐去粘贴资料摘要的来源
	 */
	public static WikiOriginVO from(WikiOriginDTO item) {
		return item == null ? null
				: new WikiOriginVO(item.kind(), "TEXT".equals(item.kind()) ? "" : item.sourceId(), item.sourceVersion(),
						item.batchId(), item.model(), item.providerVersion(), item.promptVersion(), item.createdAt());
	}
}
