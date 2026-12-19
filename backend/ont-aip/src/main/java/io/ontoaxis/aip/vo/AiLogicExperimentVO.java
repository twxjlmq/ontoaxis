package io.ontoaxis.aip.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import io.ontoaxis.aip.dto.EvalLayerDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 在固定发布版选择一至四个模型步骤，预览和实际运行使用相同的笛卡尔积顺序。
 *
 * @param name 实验名称
 * @param block 要调整的模型块
 * @param models 模型列表
 * @param prompts 实验提示词
 * @param layers 其他候选模型步骤
 * @param version 评估集修订
 * @param release 正式发布版
 * @param pricePerCall 估算单价
 * @param iterations 迭代次数
 * @param confirmed 已确认本次全部外发
 * @param graderConfirmed 已确认模型裁判外发
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "运行 AI 函数组合实验")
public record AiLogicExperimentVO(
		@Schema(description = "实验名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 50) String name,
		@Schema(description = "模型块名",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 64) String block,
		@Schema(description = "候选模型", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(min = 1,
				max = 6) List<@NotNull @Valid EvalModelVO> models,
		@Schema(description = "候选指令", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(min = 1,
				max = 6) List<@NotBlank @Size(max = 4000) String> prompts,
		@Schema(description = "评估修订", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Positive Long version,
		@Schema(description = "正式版本", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Positive Long release,
		@Schema(description = "估算单价", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero @Digits(
				integer = 6, fraction = 6) BigDecimal pricePerCall,
		@Schema(description = "迭代次数",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1) @Max(3) Integer iterations,
		@Schema(description = "确认外发", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean confirmed,
		@Schema(description = "确认裁判外发") Boolean graderConfirmed,
		@Schema(description = "其他候选模型步骤") @Size(max = 3) List<@NotNull @Valid EvalLayerVO> layers) {
	/**
	 * @return 保留旧版首步骤契约，按用户选择顺序展开所有步骤
	 */
	public List<EvalLayerDTO> dimensions() {
		List<EvalLayerDTO> result = new ArrayList<>();
		result.add(new EvalLayerVO(block, models, prompts).toDTO());
		if (layers != null)
			layers.forEach(layer -> result.add(layer.toDTO()));
		return List.copyOf(result);
	}

	@Override
	public String toString() {
		return "AiLogicExperimentVO[redacted]";
	}
}
