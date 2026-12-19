package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 实验中一个可独立调整的已发布模型步骤。
 *
 * @param block 步骤名
 * @param models 候选模型
 * @param prompts 候选指令
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalLayerDTO(String block, List<EvalModelDTO> models, List<String> prompts) {
	/** 固定试验参数顺序。 */
	public EvalLayerDTO {
		models = List.copyOf(models);
		prompts = List.copyOf(prompts);
	}

	@Override
	public String toString() {
		return "EvalLayerDTO[redacted]";
	}
}
