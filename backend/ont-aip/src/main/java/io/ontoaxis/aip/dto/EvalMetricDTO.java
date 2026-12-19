package io.ontoaxis.aip.dto;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 复用同一目标执行结果的独立评估条件。
 *
 * @param name 指标名称
 * @param block 中间步骤名或空串
 * @param matchMode 判定方式
 * @param expectedColumn 预期列名
 * @param ignoreCase 忽略大小写
 * @param ignoreWhitespace 忽略空白
 * @param threshold 数值阈值
 * @param grader 模型或自定义函数
 * @param targets 适用目标序号，空为全部
 * @param goal 布尔期望，默认真
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalMetricDTO(@Schema(description = "指标名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "中间步骤名或空串", requiredMode = Schema.RequiredMode.REQUIRED) String block,
		@Schema(description = "判定方式", requiredMode = Schema.RequiredMode.REQUIRED) String matchMode,
		@Schema(description = "预期列名", requiredMode = Schema.RequiredMode.REQUIRED) String expectedColumn,
		@Schema(description = "忽略大小写", requiredMode = Schema.RequiredMode.REQUIRED) boolean ignoreCase,
		@Schema(description = "忽略空白", requiredMode = Schema.RequiredMode.REQUIRED) boolean ignoreWhitespace,
		@Schema(description = "数值阈值", requiredMode = Schema.RequiredMode.NOT_REQUIRED) Double threshold,
		@Schema(description = "模型或自定义函数", requiredMode = Schema.RequiredMode.NOT_REQUIRED) EvalGraderDTO grader,
		@Schema(description = "适用目标序号，空为全部", requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<Integer> targets,
		@Schema(description = "布尔期望，默认真", requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean goal) {

	/** 未指定范围时应用到全部目标。 */
	public EvalMetricDTO {
		targets = targets == null ? List.of() : List.copyOf(targets);
		goal = goal == null || goal;
		block = block == null ? "" : block;
		expectedColumn = expectedColumn == null ? "" : expectedColumn;
	}

	@Override
	public String toString() {
		return "EvalMetricDTO[redacted]";
	}
}
