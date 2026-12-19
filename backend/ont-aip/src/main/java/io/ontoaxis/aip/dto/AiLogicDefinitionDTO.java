package io.ontoaxis.aip.dto;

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
public record AiLogicDefinitionDTO(String name, String description, List<String> inputs, List<AiLogicBlockDTO> blocks,
		String output, String outputType) {
	/** 固定集合内容。 */
	public AiLogicDefinitionDTO {
		inputs = List.copyOf(inputs);
		blocks = List.copyOf(blocks);
	}

	@Override
	public String toString() {
		return "AiLogicDefinitionDTO[redacted]";
	}
}
