package io.ontoaxis.aip.dto;

import java.util.Map;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 在目标执行前试算的 AIP Logic 准备函数。
 *
 * @param resourceId 函数标识
 * @param release 发布版本
 * @param bindings 输入名称与测试列的映射
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "本体准备函数")
public record EvalPreparationDTO(
		@Schema(description = "函数标识", requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Schema(description = "发布版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "输入名称与测试列的映射",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> bindings) {
	/** 固定准备映射。 */
	public EvalPreparationDTO {
		bindings = Map.copyOf(bindings);
	}

	@Override
	public String toString() {
		return "EvalPreparationDTO[redacted]";
	}
}
