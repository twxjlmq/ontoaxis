package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.enums.AiLogicOutputType;
import io.ontoaxis.core.validation.EnumValue;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * AI 函数编排。
 *
 * @param name 名称
 * @param description 说明
 * @param inputs 输入变量名
 * @param blocks 有序步骤
 * @param output 输出变量
 * @param outputType 返回类型
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数编排")
public record AiLogicDefinitionVO(
		@NotBlank @Size(max = 100) @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 1000) @Schema(description = "说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @Size(max = 12) @Schema(description = "输入变量名",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Size(max = 64) String> inputs,
		@NotNull @Size(max = 12) @Schema(description = "有序步骤",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull AiLogicBlockVO> blocks,
		@NotNull @Size(max = 64) @Schema(description = "输出变量",
				requiredMode = Schema.RequiredMode.REQUIRED) String output,
		@NotNull @Size(max = 20) @EnumValue(enumClass = AiLogicOutputType.class) @Schema(
				implementation = AiLogicOutputType.class, description = "返回类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String outputType) {

	/**
	 * @return 业务定义
	 */
	public AiLogicDefinitionDTO toDTO() {
		return new AiLogicDefinitionDTO(name, description, inputs, blocks.stream().map(AiLogicBlockVO::toDTO).toList(),
				output, outputType);
	}

	/**
	 * @param item AI 函数编排
	 * @return 接口视图
	 */
	public static AiLogicDefinitionVO from(AiLogicDefinitionDTO item) {
		return new AiLogicDefinitionVO(item.name(), item.description(), item.inputs(),
				item.blocks().stream().map(AiLogicBlockVO::from).toList(), item.output(), item.outputType());
	}

	@Override
	public String toString() {
		return "AiLogicDefinitionVO[redacted]";
	}
}
