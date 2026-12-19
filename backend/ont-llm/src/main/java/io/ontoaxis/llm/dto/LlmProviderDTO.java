package io.ontoaxis.llm.dto;

import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 已注册模型配置，包含接入地址和密钥设置状态，不包含密钥。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record LlmProviderDTO(String id, String name, String preset, String endpoint, boolean keyConfigured,
		List<String> models, boolean enabled, long version, RecordAuditDTO audit) {
}
