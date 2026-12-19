package io.ontoaxis.aip.dto;

/**
 * 关联目录项，仅提供双向名称和端点，不返回外键与来源映射。
 *
 * @param id 关联类型标识
 * @param code 编码
 * @param sourceTypeId 来源类型标识
 * @param targetTypeId 目标类型标识
 * @param forwardName 正向名称
 * @param reverseName 反向名称
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpLinkTypeDTO(String id, String code, String sourceTypeId, String targetTypeId, String forwardName,
		String reverseName) {
}
