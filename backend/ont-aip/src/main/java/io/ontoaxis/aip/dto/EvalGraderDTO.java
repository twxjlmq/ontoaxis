package io.ontoaxis.aip.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Map;

/**
 * 绑定已注册模型或确定性函数，执行时始终复核该版本。
 *
 * @param resourceId 提供商或函数标识
 * @param version 提供商配置版本或发布版
 * @param model 模型名
 * @param rubric 判分标准
 * @param bindings 形参到 actual 或 expected 的映射
 * @param direction MIN 设下限，MAX 设上限
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalGraderDTO(
		@Schema(description = "提供商或函数标识", requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Schema(description = "提供商配置版本或发布版", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "模型名", requiredMode = Schema.RequiredMode.NOT_REQUIRED) String model,
		@Schema(description = "判分标准", requiredMode = Schema.RequiredMode.NOT_REQUIRED) String rubric,
		@Schema(description = "形参到 actual 或 expected 的映射",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) Map<String, String> bindings,
		@Schema(description = "MIN 设下限，MAX 设上限", requiredMode = Schema.RequiredMode.NOT_REQUIRED) String direction) {
	/** 未使用的可选字段统一为空。 */
	public EvalGraderDTO {
		model = model == null ? "" : model.strip();
		rubric = rubric == null ? "" : rubric.strip();
		bindings = bindings == null ? Map.of() : Map.copyOf(bindings);
		direction = direction == null || direction.isEmpty() ? "MIN" : direction;
	}

	@Override
	public String toString() {
		return "EvalGraderDTO[redacted]";
	}
}
