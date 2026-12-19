package io.ontoaxis.aip.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 执行已保存套件的指定目标与用例。
 *
 * @param version 套件修订号
 * @param confirmed 确认外发范围
 * @param graderConfirmed 单独确认模型裁判
 * @param caseNumber 用例序号，零为全部
 * @param iterations 每例迭代次数
 * @param targets 所选目标序号，从一开始
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuiteRunVO(@Schema(description = "套件修订号", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "确认外发范围", requiredMode = Schema.RequiredMode.REQUIRED) boolean confirmed,
		@Schema(description = "单独确认模型裁判", requiredMode = Schema.RequiredMode.REQUIRED) boolean graderConfirmed,
		@Schema(description = "用例序号，零为全部", requiredMode = Schema.RequiredMode.REQUIRED) int caseNumber,
		@Schema(description = "每例迭代次数", requiredMode = Schema.RequiredMode.REQUIRED) int iterations,
		@Schema(description = "所选目标序号，从一开始",
				requiredMode = Schema.RequiredMode.REQUIRED) @jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(
						max = 4) List<@jakarta.validation.constraints.NotNull Integer> targets) {

}
