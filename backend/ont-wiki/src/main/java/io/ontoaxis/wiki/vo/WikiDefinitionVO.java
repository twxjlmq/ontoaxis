package io.ontoaxis.wiki.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.enums.WikiCategory;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 词条内容。
 *
 * @param title 词条标题
 * @param topic 目录主题
 * @param category 知识类别
 * @param body Markdown 正文
 * @param aliases 检索别名
 * @param scope 适用范围
 * @param source 来源说明
 * @param validFrom 生效日期，空串为不限
 * @param validUntil 到期日期，空串为不限
 * @param references 相关资源
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "词条内容")
public record WikiDefinitionVO(
		@NotBlank @Size(max = 120) @Schema(description = "词条标题",
				requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@NotBlank @Size(max = 100) @Schema(description = "目录主题",
				requiredMode = Schema.RequiredMode.REQUIRED) String topic,
		@NotNull @EnumValue(enumClass = WikiCategory.class) @Schema(description = "知识类别",
				implementation = WikiCategory.class, requiredMode = Schema.RequiredMode.REQUIRED) String category,
		@NotNull @Size(max = 50000) @Schema(description = "Markdown 正文",
				requiredMode = Schema.RequiredMode.REQUIRED) String body,
		@NotNull @Size(max = 20) @Schema(description = "检索别名",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 80) String> aliases,
		@NotNull @Size(max = 1000) @Schema(description = "适用范围",
				requiredMode = Schema.RequiredMode.REQUIRED) String scope,
		@NotNull @Size(max = 2000) @Schema(description = "来源说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String source,
		@NotNull @Size(max = 10) @Schema(description = "生效日期，空串为不限",
				requiredMode = Schema.RequiredMode.REQUIRED) String validFrom,
		@NotNull @Size(max = 10) @Schema(description = "到期日期，空串为不限",
				requiredMode = Schema.RequiredMode.REQUIRED) String validUntil,
		@NotNull @Size(max = 20) @Schema(description = "相关资源",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid WikiReferenceVO> references) {

	/**
	 * @param item 服务返回的词条内容
	 * @return 接口视图
	 */
	public static WikiDefinitionVO from(WikiDefinitionDTO item) {
		return new WikiDefinitionVO(item.title(), item.topic(), item.category(), item.body(), item.aliases(),
				item.scope(), item.source(), item.validFrom(), item.validUntil(),
				item.references().stream().map(WikiReferenceVO::from).toList());
	}

	/**
	 * @return 业务服务使用的词条内容
	 */
	public WikiDefinitionDTO toDTO() {
		return new WikiDefinitionDTO(title, topic, category, body, aliases, scope, source, validFrom, validUntil,
				references.stream().map(WikiReferenceVO::toDTO).toList());
	}
}
