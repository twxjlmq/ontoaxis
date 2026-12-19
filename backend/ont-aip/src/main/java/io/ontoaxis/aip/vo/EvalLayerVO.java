package io.ontoaxis.aip.vo;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.aip.dto.EvalLayerDTO;

/**
 * 实验中一个模型步骤的候选项。
 *
 * @param block 步骤名
 * @param models 候选模型
 * @param prompts 候选指令
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "实验模型步骤")
public record EvalLayerVO(
		@Schema(description = "模型块名",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 64) String block,
		@Schema(description = "候选模型", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(min = 1,
				max = 6) List<@NotNull @Valid EvalModelVO> models,
		@Schema(description = "候选指令", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(min = 1,
				max = 6) List<@NotBlank @Size(max = 4000) String> prompts) {
	/**
	 * @return 仅含已注册模型引用的实验维度
	 */
	public EvalLayerDTO toDTO() {
		return new EvalLayerDTO(block, models.stream().map(EvalModelVO::toDTO).toList(), prompts);
	}

	@Override
	public String toString() {
		return "EvalLayerVO[redacted]";
	}
}
