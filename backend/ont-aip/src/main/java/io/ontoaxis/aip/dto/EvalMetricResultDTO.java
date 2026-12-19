package io.ontoaxis.aip.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 单项判定。发生异常时不应用布尔取反。
 *
 * @param name 指标名称
 * @param status PASSED、FAILED 或 ERROR
 * @param score 数值得分
 * @param errorCode 异常编码
 * @param graderSpan 独立评分调用
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalMetricResultDTO(
		@Schema(description = "指标名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "PASSED、FAILED 或 ERROR", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "数值得分", requiredMode = Schema.RequiredMode.NOT_REQUIRED) Double score,
		@Schema(description = "异常编码", requiredMode = Schema.RequiredMode.REQUIRED) String errorCode,
		@Schema(description = "独立评分调用", requiredMode = Schema.RequiredMode.NOT_REQUIRED) AgentSpanDTO graderSpan) {

}
