package io.ontoaxis.aip.dto;

import java.util.Map;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 多目标共享的用例数据。
 *
 * @param name 用例名称
 * @param values 测试列
 * @param scenario 每次执行独立初始化的场景
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalCaseDTO(@Schema(description = "用例名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "测试列", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> values,
		@Schema(description = "每次执行独立初始化的场景",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) EvalScenarioDTO scenario) {

	@Override
	public String toString() {
		return "EvalCaseDTO[redacted]";
	}
}
