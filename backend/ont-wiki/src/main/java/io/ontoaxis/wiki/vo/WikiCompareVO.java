package io.ontoaxis.wiki.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对照两篇生效知识的标题和正文前 2000 字
 *
 * @param id 词条标识
 * @param release 生效发布版本
 * @param otherId 对照词条标识
 * @param otherRelease 对照版本
 * @param providerId 提供商标识
 * @param version 提供商注册版本
 * @param model 模型名称
 * @param confirmed 本次已确认发送给模型
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对照两篇生效知识的标题和正文前 2000 字")
public record WikiCompareVO(
		@NotBlank @Size(max = 36) @Schema(description = "词条标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotNull @Positive @Schema(description = "生效发布版本", requiredMode = Schema.RequiredMode.REQUIRED) Long release,
		@NotBlank @Size(max = 36) @Schema(description = "对照词条标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String otherId,
		@NotNull @Positive @Schema(description = "对照版本", requiredMode = Schema.RequiredMode.REQUIRED) Long otherRelease,
		@NotBlank @Size(max = 64) @Schema(description = "提供商标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String providerId,
		@NotNull @PositiveOrZero @Schema(description = "提供商注册版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotBlank @Size(max = 128) @Schema(description = "模型名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@NotNull @Schema(description = "本次已确认发送给模型", requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed) {
	@Override
	public String toString() {
		return "WikiCompareVO[redacted]";
	}
}
