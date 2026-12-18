package io.ontoaxis.logic.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.logic.dto.LogicStepDTO;

/**
 * 计算步骤结果。
 *
 * @param name 步骤名称
 * @param type 结果类型
 * @param value 结果文本
 * @param elapsedUs 计算耗时（微秒）
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "计算步骤结果")
public record LogicStepVO(@Schema(description = "步骤名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "结果类型", requiredMode = Schema.RequiredMode.REQUIRED) String type,
		@Schema(description = "结果文本", requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@Schema(description = "计算耗时（微秒）", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedUs) {
	/**
	 * @param item 执行服务返回的结果
	 * @return 对外响应
	 */
	public static LogicStepVO from(LogicStepDTO item) {
		return new LogicStepVO(item.name(), item.type(), item.value(), item.elapsedUs());
	}
}
