package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.ExecutionModelDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 模型实际计量
 *
 * @param model 模型
 * @param calls 调用数
 * @param reported 完整计量数
 * @param inputTokens 输入计量
 * @param outputTokens 输出计量
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionModelVO(@Schema(description = "模型", requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@Schema(description = "调用数", requiredMode = Schema.RequiredMode.REQUIRED) long calls,
		@Schema(description = "完整计量数", requiredMode = Schema.RequiredMode.REQUIRED) long reported,
		@Schema(description = "输入计量", requiredMode = Schema.RequiredMode.REQUIRED) long inputTokens,
		@Schema(description = "输出计量", requiredMode = Schema.RequiredMode.REQUIRED) long outputTokens) {
	/**
	 * @param row 可见的运行数据
	 * @return 前端展示信息
	 */
	public static ExecutionModelVO from(ExecutionModelDTO row) {
		return new ExecutionModelVO(row.model(), row.calls(), row.reported(), row.inputTokens(), row.outputTokens());
	}
}
