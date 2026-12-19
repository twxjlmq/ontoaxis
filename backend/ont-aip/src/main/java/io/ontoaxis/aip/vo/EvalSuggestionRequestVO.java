package io.ontoaxis.aip.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 只接受外发列名和说明，不接收评估集原始数据。
 *
 * @param model 注册模型
 * @param columns 用户选定的列名
 * @param expectedColumns 预期结果列
 * @param instructions 业务描述及测试方向
 * @param caseCount 用例数量
 * @param metricCount 评估器数量
 * @param confirmed 本次外发确认
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "生成评估用例及评估器")
public record EvalSuggestionRequestVO(
		@Valid @NotNull @Schema(description = "注册模型", requiredMode = Schema.RequiredMode.REQUIRED) EvalModelVO model,
		@NotNull @Size(min = 1, max = 24) @Schema(description = "选定列名",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 64) String> columns,
		@NotNull @Size(max = 24) @Schema(description = "预期结果列名",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 64) String> expectedColumns,
		@NotBlank @Size(max = 1200) @Schema(description = "业务描述及测试方向",
				requiredMode = Schema.RequiredMode.REQUIRED) String instructions,
		@NotNull @Min(0) @Max(3) @Schema(description = "生成用例数，零为跳过",
				requiredMode = Schema.RequiredMode.REQUIRED) Integer caseCount,
		@NotNull @Min(0) @Max(2) @Schema(description = "生成评估器数，零为跳过",
				requiredMode = Schema.RequiredMode.REQUIRED) Integer metricCount,
		@NotNull @Schema(description = "确认本次外发", requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed) {

	@Override
	public String toString() {
		return "EvalSuggestionRequestVO[redacted]";
	}
}
