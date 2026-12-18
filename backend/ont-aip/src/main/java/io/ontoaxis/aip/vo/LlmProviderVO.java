package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.LlmProviderDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 向管理员展示的接入配置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "LLM 提供商")
public record LlmProviderVO(@Schema(description = "提供商标识") String id, @Schema(description = "显示名称") String name,
		@Schema(description = "模板标识，空值为自定义", nullable = true) String preset,
		@Schema(description = "完整模型接口地址") String endpoint, @Schema(description = "是否已设置密钥") boolean keyConfigured,
		@Schema(description = "可用模型") List<String> models, @Schema(description = "是否启用") boolean enabled,
		@Schema(description = "配置版本") long version, @Schema(description = "操作记录") RecordAuditDTO audit) {
	/**
	 * @param row 提供商配置
	 * @return 管理端展示值
	 */
	public static LlmProviderVO from(LlmProviderDTO row) {
		return new LlmProviderVO(row.id(), row.name(), row.preset(), row.endpoint(), row.keyConfigured(), row.models(),
				row.enabled(), row.version(), row.audit());
	}
}
