package io.ontoaxis.wiki.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 为当前发布版本建立检索索引，全文分块需单独确认
 *
 * @param release 生效发布版本
 * @param providerId 提供商标识
 * @param version 提供商注册版本
 * @param model 模型名称
 * @param confirmed 本次已确认发送给模型
 * @param fullText 已确认外发全篇，未提供时仅允许两千字以内的正文
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "为当前发布版本建立检索索引，全文分块需单独确认")
public record WikiIndexVO(
		@NotNull @Positive @Schema(description = "生效发布版本", requiredMode = Schema.RequiredMode.REQUIRED) Long release,
		@NotBlank @Size(max = 64) @Schema(description = "提供商标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String providerId,
		@NotNull @PositiveOrZero @Schema(description = "提供商注册版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotBlank @Size(max = 128) @Schema(description = "模型名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@NotNull @Schema(description = "本次已确认发送给模型", requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed,
		@Schema(description = "已确认按页分块外发完整正文", requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean fullText) {
	@Override
	public String toString() {
		return "WikiIndexVO[redacted]";
	}
}
