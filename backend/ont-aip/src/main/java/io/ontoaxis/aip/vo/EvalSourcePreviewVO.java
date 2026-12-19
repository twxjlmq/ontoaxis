package io.ontoaxis.aip.vo;

import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 预览对象集合评估样本。
 *
 * @param setId 集合标识
 * @param setVersion 固定的集合版本
 * @param bindings 输入名到对象属性编码的映射
 * @param expectedProperty 预期输出属性，留空使用手工期望
 * @param limit 预览的最大样本数
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "预览对象集合评估样本")
public record EvalSourcePreviewVO(
		@NotBlank @Size(min = 36, max = 36) @Schema(description = "集合标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String setId,
		@Positive @Schema(description = "固定的集合版本", requiredMode = Schema.RequiredMode.REQUIRED) long setVersion,
		@NotNull @Size(max = 12) @Schema(description = "输入名到对象属性编码的映射",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 64) String, @NotBlank @Size(
						max = 64) String> bindings,
		@NotNull @Size(max = 64) @Schema(description = "预期输出属性，留空使用手工期望",
				requiredMode = Schema.RequiredMode.REQUIRED) String expectedProperty,
		@Min(1) @Max(8) @Schema(description = "预览的最大样本数", requiredMode = Schema.RequiredMode.REQUIRED) int limit) {

	@Override
	public String toString() {
		return "EvalSource[redacted]";
	}
}
