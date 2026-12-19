package io.ontoaxis.wiki.dto;

/**
 * 单次知识沉淀请求。
 *
 * @param kind 来源类别
 * @param sourceId 业务标识
 * @param sourceVersion 预览版本
 * @param text 粘贴资料
 * @param title 知识标题
 * @param topic 主题
 * @param category 知识类别
 * @param notes 用户补充
 * @param providerId 注册提供商
 * @param providerVersion 配置版本
 * @param model 指定模型
 * @param confirmed 本次是否同意外发
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiCandidateDTO(String kind, String sourceId, long sourceVersion, String text, String title,
		String topic, String category, String notes, String providerId, long providerVersion, String model,
		boolean confirmed) {

	@Override
	public String toString() {
		return "WikiCandidateDTO[redacted]";
	}
}
