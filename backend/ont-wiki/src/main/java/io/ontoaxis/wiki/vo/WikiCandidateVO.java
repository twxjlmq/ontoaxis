package io.ontoaxis.wiki.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.wiki.enums.WikiSourceKind;
import io.ontoaxis.wiki.dto.WikiCandidateDTO;
import io.ontoaxis.wiki.enums.WikiCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 整理知识草稿。
 *
 * @param kind 来源类别
 * @param sourceId 业务来源标识，粘贴资料传空串
 * @param text 粘贴资料，其他来源传空串
 * @param sourceVersion 预览来源版本
 * @param title 知识标题
 * @param topic 目录主题
 * @param category 知识类别
 * @param notes 用户补充
 * @param providerId 注册提供商，人工整理时传空串
 * @param providerVersion 提供商配置版本，人工整理时传零
 * @param model 指定模型，人工整理时传空串
 * @param confirmed 已授权向本次选择的模型外发
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "整理知识草稿")
public record WikiCandidateVO(
		@NotNull @EnumValue(enumClass = WikiSourceKind.class) @Schema(description = "来源类别",
				implementation = WikiSourceKind.class, requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@NotNull @Size(max = 36) @Schema(description = "业务来源标识，粘贴资料传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String sourceId,
		@NotNull @Size(max = 12000) @Schema(description = "粘贴资料，其他来源传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String text,
		@PositiveOrZero @Schema(description = "预览来源版本", requiredMode = Schema.RequiredMode.REQUIRED) long sourceVersion,
		@NotBlank @Size(max = 120) @Schema(description = "知识标题",
				requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@NotBlank @Size(max = 100) @Schema(description = "目录主题",
				requiredMode = Schema.RequiredMode.REQUIRED) String topic,
		@NotNull @EnumValue(enumClass = WikiCategory.class) @Schema(description = "知识类别",
				implementation = WikiCategory.class, requiredMode = Schema.RequiredMode.REQUIRED) String category,
		@NotNull @Size(max = 4000) @Schema(description = "用户补充",
				requiredMode = Schema.RequiredMode.REQUIRED) String notes,
		@NotNull @Size(max = 64) @Schema(description = "注册提供商，人工整理时传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String providerId,
		@PositiveOrZero @Schema(description = "提供商配置版本，人工整理时传零",
				requiredMode = Schema.RequiredMode.REQUIRED) long providerVersion,
		@NotNull @Size(max = 128) @Schema(description = "指定模型，人工整理时传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@NotNull @Schema(description = "已授权向本次选择的模型外发",
				requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed) {

	/**
	 * @return 本次整理的材料和授权范围
	 */
	public WikiCandidateDTO toDTO() {
		return new WikiCandidateDTO(kind, sourceId, sourceVersion, text, title, topic, category, notes, providerId,
				providerVersion, model, confirmed);
	}

	@Override
	public String toString() {
		return "WikiCandidateVO[redacted]";
	}
}
