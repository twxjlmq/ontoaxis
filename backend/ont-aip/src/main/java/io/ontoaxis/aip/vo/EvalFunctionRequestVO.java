package io.ontoaxis.aip.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 仅根据明确允许外发的判分说明与标量类型生成函数。
 *
 * @param model 已注册模型
 * @param instructions 评估标准
 * @param inputType 实际值和预期值的共同类型
 * @param outputType 判定结果类型
 * @param confirmed 已确认本次模型请求
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "生成评估函数草稿")
public record EvalFunctionRequestVO(
		@Valid @NotNull @Schema(description = "注册模型", requiredMode = Schema.RequiredMode.REQUIRED) EvalModelVO model,
		@NotBlank @Size(max = 1200) @Schema(description = "判分说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String instructions,
		@Pattern(regexp = "STRING|NUMBER") @Schema(description = "实际值及预期值类型，默认 STRING", allowableValues = {
				"STRING", "NUMBER" }) String inputType,
		@NotNull @Pattern(regexp = "BOOLEAN|NUMBER") @Schema(description = "判定结果类型",
				allowableValues = { "BOOLEAN", "NUMBER" },
				requiredMode = Schema.RequiredMode.REQUIRED) String outputType,
		@NotNull @Schema(description = "确认外发", requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed){

	@Override
	public String toString() {
		return "EvalFunctionRequestVO[redacted]";
	}
}
