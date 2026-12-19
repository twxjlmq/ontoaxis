package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 保存助手。
 *
 * @param version 当前版本，新建传零
 * @param definition 助手配置
 * @param note 保存说明
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存助手")
public record AgentSaveVO(
		@NotNull @PositiveOrZero @Schema(description = "当前版本，新建传零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Valid @Schema(description = "助手配置",
				requiredMode = Schema.RequiredMode.REQUIRED) AgentDefinitionVO definition,
		@NotNull @Size(max = 500) @Schema(description = "保存说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String note) {
	@Override
	public String toString() {
		return "AgentSaveVO[redacted]";
	}
}
