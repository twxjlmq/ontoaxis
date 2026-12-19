package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 当前问题与授权范围。
 *
 * @param version 会话版本
 * @param question 当前问题
 * @param keyword 检索词，空串按问题检索，模型模式禁用
 * @param references 显式选择的已发布知识
 * @param providerId 模型提供商标识，空串表示本地检索
 * @param providerVersion 配置版本，本地检索传零
 * @param model 模型名称，本地检索传空串
 * @param confirmed 本次明确同意提交给所选模型
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatAskDTO(long version, String question, String keyword, List<ChatReferenceDTO> references,
		String providerId, long providerVersion, String model, boolean confirmed) {

	/** 固定当前轮次数据。 */
	public ChatAskDTO {
		references = List.copyOf(references);
	}

	@Override
	public String toString() {
		return "ChatAskDTO[redacted]";
	}
}
