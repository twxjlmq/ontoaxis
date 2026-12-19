package io.ontoaxis.aip.dto;

/**
 * 当前有效关联的两端和方向。
 *
 * @param id 关联实例标识
 * @param version 关联实例版本
 * @param sourceId 来源对象标识
 * @param sourceTitle 来源对象标题
 * @param targetId 目标对象标识
 * @param targetTitle 目标对象标题
 * @param forwardName 正向名称
 * @param reverseName 反向名称
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpLinkDTO(String id, long version, String sourceId, String sourceTitle, String targetId,
		String targetTitle, String forwardName, String reverseName) {

	@Override
	public String toString() {
		return "McpLinkDTO[redacted]";
	}
}
