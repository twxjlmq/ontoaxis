package io.ontoaxis.aip.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 只接收运行与模型标识，诊断数据由服务端读取。
 *
 * @param runId 评估运行标识
 * @param providerId 提供商标识
 * @param providerVersion 模型配置版本
 * @param model 模型名称
 * @param confirmed 用户单独确认本轮外发
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "分析本次评估未通过的条件和异常")
public record EvalAnalysisVO(
		@Schema(description = "评估运行标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 36) String runId,
		@Schema(description = "提供商",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 64) String providerId,
		@Schema(description = "模型版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long providerVersion,
		@Schema(description = "指定模型",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 128) String model,
		@Schema(description = "已确认分析范围", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean confirmed) {
}
