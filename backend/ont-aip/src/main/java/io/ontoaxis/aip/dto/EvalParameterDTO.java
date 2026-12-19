package io.ontoaxis.aip.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 用于运行分组的实验参数，不含指令正文。
 *
 * @param block 模型步骤
 * @param model 模型名称
 * @param providerId 模型提供商标识
 * @param providerVersion 模型提供商版本
 * @param modelNumber 模型序号，从一开始
 * @param promptNumber 提示词序号，从一开始
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "实验参数摘要")
public record EvalParameterDTO(@Schema(description = "模型步骤", requiredMode = Schema.RequiredMode.REQUIRED) String block,
		@Schema(description = "模型名称", requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@Schema(description = "模型提供商标识", requiredMode = Schema.RequiredMode.REQUIRED) String providerId,
		@Schema(description = "模型提供商版本", requiredMode = Schema.RequiredMode.REQUIRED) long providerVersion,
		@Schema(description = "模型序号，从一开始", requiredMode = Schema.RequiredMode.REQUIRED) int modelNumber,
		@Schema(description = "提示词序号，从一开始", requiredMode = Schema.RequiredMode.REQUIRED) int promptNumber) {

}
