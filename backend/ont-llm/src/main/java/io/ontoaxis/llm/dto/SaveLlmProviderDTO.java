package io.ontoaxis.llm.dto;

import java.util.List;

/**
 * 单次写入命令。密钥只允许传入，不能用于返回管理详情。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record SaveLlmProviderDTO(String name, String preset, String endpoint, String apiKey, boolean clearApiKey,
		List<String> models, boolean enabled, long version) {
	@Override
	public String toString() {
		return "SaveLlmProviderDTO[redacted]";
	}
}
