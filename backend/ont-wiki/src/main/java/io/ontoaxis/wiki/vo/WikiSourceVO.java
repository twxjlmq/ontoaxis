package io.ontoaxis.wiki.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.wiki.enums.WikiSourceKind;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 选定的知识来源。
 *
 * @param kind 来源类别
 * @param sourceId 业务来源标识，粘贴资料传空串
 * @param text 粘贴资料，其他来源传空串
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "选定的知识来源")
public record WikiSourceVO(
		@NotNull @EnumValue(enumClass = WikiSourceKind.class) @Schema(description = "来源类别",
				implementation = WikiSourceKind.class, requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@NotNull @Size(max = 36) @Schema(description = "业务来源标识，粘贴资料传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String sourceId,
		@NotNull @Size(max = 12000) @Schema(description = "粘贴资料，其他来源传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String text) {

	@Override
	public String toString() {
		return "WikiSourceVO[redacted]";
	}
}
