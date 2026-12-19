package io.ontoaxis.aip.vo;

import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import io.ontoaxis.aip.dto.EvalSourceDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 固定对象集合评估样本。
 *
 * @param setId 集合标识
 * @param setVersion 固定的集合版本
 * @param bindings 输入名到对象属性编码的映射
 * @param expectedProperty 预期输出属性，留空使用手工期望
 * @param row 样本序号，从一开始
 * @param fingerprint 预览时确认的样本指纹
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "固定对象集合评估样本")
public record EvalSourceVO(
		@NotBlank @Size(min = 36, max = 36) @Schema(description = "集合标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String setId,
		@Positive @Schema(description = "固定的集合版本", requiredMode = Schema.RequiredMode.REQUIRED) long setVersion,
		@NotNull @Size(max = 12) @Schema(description = "输入名到对象属性编码的映射",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 64) String, @NotBlank @Size(
						max = 64) String> bindings,
		@NotNull @Size(max = 64) @Schema(description = "预期输出属性，留空使用手工期望",
				requiredMode = Schema.RequiredMode.REQUIRED) String expectedProperty,
		@Min(1) @Max(8) @Schema(description = "样本序号，从一开始", requiredMode = Schema.RequiredMode.REQUIRED) int row,
		@NotBlank @Size(min = 64, max = 64) @Schema(description = "预览时确认的样本指纹",
				requiredMode = Schema.RequiredMode.REQUIRED) String fingerprint) {

	/**
	 * @return 已提交的固定映射
	 */
	public EvalSourceDTO toDTO() {
		return new EvalSourceDTO(setId, setVersion, bindings, expectedProperty, row, fingerprint);
	}

	/**
	 * @param source 固定映射，手工用例为空
	 * @return 可持久化的样本来源
	 */
	public static EvalSourceVO from(EvalSourceDTO source) {
		return source == null ? null : new EvalSourceVO(source.setId(), source.setVersion(), source.bindings(),
				source.expectedProperty(), source.row(), source.fingerprint());
	}

	@Override
	public String toString() {
		return "EvalSource[redacted]";
	}
}
