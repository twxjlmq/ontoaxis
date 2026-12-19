package io.ontoaxis.aip.dto;

import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 针对场景中单个对象或动作步骤的变更。
 *
 * @param operation CREATE 创建、EDIT 修改、DELETE 删除
 * @param object 动作步骤名或合成类型和局部标识，例如 Order/1
 * @param properties 创建或修改的文本属性，删除时使用空映射
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "隔离场景中的一次操作")
public record EvalScenarioEditDTO(
		@Schema(description = "操作类型 CREATE、EDIT、DELETE、LINK 或 UNLINK",
				requiredMode = Schema.RequiredMode.REQUIRED) String operation,
		@Schema(description = "动作步骤名或合成类型和局部标识", example = "Order/1",
				requiredMode = Schema.RequiredMode.REQUIRED) String object,
		@Schema(description = "文本属性，删除时传空对象",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> properties) {

	/** 固定准备、断言或目标返回的属性。 */
	public EvalScenarioEditDTO {
		properties = Map.copyOf(properties);
	}

	@Override
	public String toString() {
		return "EvalScenarioEditDTO[redacted]";
	}

}
