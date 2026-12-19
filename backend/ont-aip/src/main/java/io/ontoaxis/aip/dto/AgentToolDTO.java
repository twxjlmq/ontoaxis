package io.ontoaxis.aip.dto;

/**
 * 允许调用的助手工具。
 *
 * @param kind 工具类型
 * @param name 工具名
 * @param description 使用说明
 * @param refId 资源标识
 * @param version 资源版本，未选择时为零
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentToolDTO(String kind, String name, String description, String refId, Long version) {
	@Override
	public String toString() {
		return "AgentToolDTO[redacted]";
	}
}
