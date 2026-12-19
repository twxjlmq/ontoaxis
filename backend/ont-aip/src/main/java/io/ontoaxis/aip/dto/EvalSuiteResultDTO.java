package io.ontoaxis.aip.dto;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 一次目标执行与所有指标结果，不保存输入、回包和场景属性值。
 *
 * @param target 实际目标版本
 * @param caseNumber 用例序号
 * @param iteration 迭代序号
 * @param status 最终状态
 * @param elapsedMs 总耗时毫秒
 * @param modelCalls 实际模型请求数
 * @param requestId 目标轨迹标识
 * @param errorCode 异常编码
 * @param metrics 联合判定明细
 * @param changes 隔离场景变更摘要
 * @param preparationId 场景准备函数标识
 * @param preparationRequestId 准备运行的链路标识
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuiteResultDTO(
		@Schema(description = "实际目标版本", requiredMode = Schema.RequiredMode.REQUIRED) EvalTargetDTO target,
		@Schema(description = "用例序号", requiredMode = Schema.RequiredMode.REQUIRED) int caseNumber,
		@Schema(description = "迭代序号", requiredMode = Schema.RequiredMode.REQUIRED) int iteration,
		@Schema(description = "最终状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "总耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "实际模型请求数", requiredMode = Schema.RequiredMode.REQUIRED) int modelCalls,
		@Schema(description = "目标轨迹标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "异常编码", requiredMode = Schema.RequiredMode.REQUIRED) String errorCode,
		@Schema(description = "联合判定明细", requiredMode = Schema.RequiredMode.REQUIRED) List<EvalMetricResultDTO> metrics,
		@Schema(description = "隔离场景变更摘要",
				requiredMode = Schema.RequiredMode.REQUIRED) List<EvalScenarioChangeDTO> changes,
		@Schema(description = "准备函数标识") String preparationId,
		@Schema(description = "准备运行链路标识") String preparationRequestId) {

}
