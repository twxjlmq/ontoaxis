package io.ontoaxis.wiki.dto;

import java.time.Instant;

/**
 * 跟随知识全生命周期的不可变来源，不重复保存原始材料。
 *
 * @param kind 来源类别
 * @param sourceId 来源标识，粘贴资料存内容摘要
 * @param sourceVersion 来源版本
 * @param batchId 提炼批次
 * @param providerId 提供商标识
 * @param model 模型名，人工整理时为空
 * @param providerVersion 模型配置版本
 * @param promptVersion 提示词版本
 * @param createdAt 提炼时间
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiOriginDTO(String kind, String sourceId, long sourceVersion, String batchId, String providerId,
		String model, long providerVersion, int promptVersion, Instant createdAt) {
}
