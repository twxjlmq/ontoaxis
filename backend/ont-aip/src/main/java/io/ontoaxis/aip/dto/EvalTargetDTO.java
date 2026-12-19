package io.ontoaxis.aip.dto;

import java.util.Map;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 固定在发布版的被测函数及独立输入映射。
 *
 * @param name 目标名称
 * @param kind LOGIC 或 AGENT
 * @param resourceId 函数或助手标识
 * @param release 发布版本
 * @param bindings 形参名到测试列名
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalTargetDTO(@Schema(description = "目标名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "LOGIC 或 AGENT", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "函数或助手标识", requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Schema(description = "发布版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "形参名到测试列名", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> bindings) {

	@Override
	public String toString() {
		return "EvalTargetDTO[redacted]";
	}
}
