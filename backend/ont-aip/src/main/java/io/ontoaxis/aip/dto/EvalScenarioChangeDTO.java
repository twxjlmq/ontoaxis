package io.ontoaxis.aip.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 可写入评估结果的场景变更摘要，不携带值或目标生成的新名称。
 *
 * @param operation 实际执行的操作
 * @param object 声明的合成对象，未声明时隐藏
 * @param properties 变更的属性名，未声明的属性名隐藏
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "隔离场景变更摘要，不含属性值")
public record EvalScenarioChangeDTO(
		@Schema(description = "实际模拟的操作", requiredMode = Schema.RequiredMode.REQUIRED) String operation,
		@Schema(description = "已声明的合成对象，其余隐藏", requiredMode = Schema.RequiredMode.REQUIRED) String object,
		@Schema(description = "变更的属性名，未声明的属性名隐藏",
				requiredMode = Schema.RequiredMode.REQUIRED) List<String> properties) {

	/** 固定调试时展示的属性名。 */
	public EvalScenarioChangeDTO {
		properties = List.copyOf(properties);
	}

}
