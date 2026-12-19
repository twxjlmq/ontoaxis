package io.ontoaxis.aip.dto;

import java.util.Map;

/**
 * 对象检索结果，仅含当前允许读取的属性。
 *
 * @param id 对象标识
 * @param title 当前可见标题
 * @param version 对象版本
 * @param properties 可见属性值
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpObjectDTO(String id, String title, long version, Map<String, String> properties) {
	/** 固定本轮获准返回的内容。 */
	public McpObjectDTO {
		properties = Map.copyOf(properties);
	}

	@Override
	public String toString() {
		return "McpObjectDTO[redacted]";
	}
}
