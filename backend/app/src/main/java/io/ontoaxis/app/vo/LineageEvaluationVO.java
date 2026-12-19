package io.ontoaxis.app.vo;

import io.ontoaxis.core.dto.LineageEvaluationDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 可见评估集的完整运行统计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "评估集的最近完整运行")
public record LineageEvaluationVO(
		@Schema(description = "运行标识，尚无完整运行时为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String runId,
		@Schema(description = "评估目标的发布版本，独立套件为零并以每个目标引用为准", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "通过用例数", requiredMode = Schema.RequiredMode.REQUIRED) int passed,
		@Schema(description = "用例总数", requiredMode = Schema.RequiredMode.REQUIRED) int total) {

	/**
	 * @param evaluation 已授权的评估结果
	 * @return 其他类型节点不提供评估结果
	 */
	public static LineageEvaluationVO from(LineageEvaluationDTO evaluation) {
		return evaluation == null ? null : new LineageEvaluationVO(evaluation.runId(), evaluation.release(),
				evaluation.passed(), evaluation.total());
	}
}
