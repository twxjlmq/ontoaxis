package io.ontoaxis.wiki.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 检索生效知识，关键词模式下提供商和模型名均传空串
 *
 * @param query 检索文本
 * @param providerId 提供商标识
 * @param version 提供商注册版本
 * @param model 模型名称
 * @param confirmed 本次已确认发送给模型
 * @param topK 结果数量，未提供时为十条
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "检索生效知识，关键词模式下提供商和模型名均传空串")
public record WikiRetrievalVO(
		@NotBlank @Size(max = 128) @Schema(description = "检索文本",
				requiredMode = Schema.RequiredMode.REQUIRED) String query,
		@NotNull @Size(max = 64) @Schema(description = "提供商标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String providerId,
		@NotNull @PositiveOrZero @Schema(description = "提供商注册版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Size(max = 128) @Schema(description = "模型名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@NotNull @Schema(description = "本次已确认发送给模型", requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed,
		@jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(10) @Schema(
				description = "最多返回的结果数，默认十条", requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer topK) {
	@Override
	public String toString() {
		return "WikiRetrievalVO[redacted]";
	}
}
