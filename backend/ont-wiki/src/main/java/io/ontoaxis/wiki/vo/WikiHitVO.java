package io.ontoaxis.wiki.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 已授权生效版本的检索排名
 *
 * @param id 词条标识
 * @param release 生效发布版本
 * @param title 词条标题
 * @param excerpt 命中位置附近至多 180 个码点
 * @param keywordRank 关键词排名，未命中为零
 * @param vectorRank 向量排名，未命中为零
 * @param chunk 分块序号，未分块为零
 * @param page PDF 页码，普通文本为零
 * @param start 摘录起点，从零开始的原文码点
 * @param end 摘录结束边界，不含该位置
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "已授权生效版本的检索排名")
public record WikiHitVO(@Schema(description = "词条标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "生效发布版本", requiredMode = Schema.RequiredMode.REQUIRED) Long release,
		@Schema(description = "词条标题", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "命中位置附近至多 180 个码点", requiredMode = Schema.RequiredMode.REQUIRED) String excerpt,
		@Schema(description = "关键词排名，未命中为零", requiredMode = Schema.RequiredMode.REQUIRED) int keywordRank,
		@Schema(description = "向量排名，未命中为零", requiredMode = Schema.RequiredMode.REQUIRED) int vectorRank,
		@Schema(description = "分块序号，未分块为零", requiredMode = Schema.RequiredMode.REQUIRED) int chunk,
		@Schema(description = "PDF 页码，普通文本为零", requiredMode = Schema.RequiredMode.REQUIRED) int page,
		@Schema(description = "摘录起点，从零开始的原文码点", requiredMode = Schema.RequiredMode.REQUIRED) int start,
		@Schema(description = "摘录结束边界，不含该位置", requiredMode = Schema.RequiredMode.REQUIRED) int end) {
	@Override
	public String toString() {
		return "WikiHitVO[redacted]";
	}
}
