package io.ontoaxis.llm.dto;

import java.util.List;

/**
 * 单轮会话的已选模型、采样温度和允许提供给模型的工具名称。工具执行与业务授权由调用方负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatModelDTO(String providerId, long providerVersion, String model, double temperature,
		List<String> tools) {
	public ChatModelDTO {
		tools = List.copyOf(tools);
	}
}
