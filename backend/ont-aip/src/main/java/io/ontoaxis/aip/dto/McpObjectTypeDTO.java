package io.ontoaxis.aip.dto;

/**
 * 提供给第三方工具的类型目录项，仅用于定位可查询对象。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpObjectTypeDTO(String id, String code, String name, long version) {
}
