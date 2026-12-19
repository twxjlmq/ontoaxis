package io.ontoaxis.wiki.dto;

import java.util.List;

/**
 * 已授权业务来源。
 *
 * @param excerpt 允许预览及提炼的摘录
 * @param version 固定版本或消息序号
 * @param evidence 需复核的正式知识版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiSourceDTO(String excerpt, long version, List<WikiEvidenceDTO> evidence) {

	@Override
	public String toString() {
		return "WikiSourceDTO[redacted]";
	}

}
