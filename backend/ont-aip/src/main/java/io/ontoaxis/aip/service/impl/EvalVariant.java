package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.EvalModelDTO;
import io.ontoaxis.core.exception.BusinessException;

import io.ontoaxis.aip.dto.EvalLayerDTO;
import io.ontoaxis.aip.dto.EvalParameterDTO;
import java.util.Set;

/**
 * 只替换指定已发布模型步骤的模型和指令，保留绑定及其他步骤。
 *
 * @param experimentId 实验分组
 * @param label 不含提示词正文的组合标签
 * @param choices 按步骤排列的参数值
 * @author 乌草坡
 * @since 0.1.0
 */
record EvalVariant(String experimentId, String label, List<Choice> choices) {

	/** 先校验完整工作量再枚举组合，末尾步骤变化最快。 */
	static List<EvalVariant> grid(String name, List<EvalLayerDTO> layers, int cases, int iterations) {
		int size = 1;
		Set<String> blocks = new HashSet<>();
		if (name.isBlank() || name.length() > 50 || name.indexOf(0) >= 0 || layers.isEmpty() || layers.size() > 4
				|| iterations < 1 || iterations > 3 || cases < 1)
			throw invalid();
		for (EvalLayerDTO layer : layers) {
			if (!blocks.add(layer.block()) || layer.models().isEmpty() || layer.prompts().isEmpty()
					|| layer.models().size() > 6 || layer.prompts().size() > 6
					|| new HashSet<>(layer.models()).size() != layer.models().size()
					|| new HashSet<>(layer.prompts()).size() != layer.prompts().size()
					|| layer.prompts().stream().anyMatch(p -> p.isBlank() || p.indexOf(0) >= 0 || p.length() > 4000))
				throw invalid();
			size *= layer.models().size() * layer.prompts().size();
			if (size > 6)
				throw invalid();
		}
		if (size < 2 || (long) cases * size * iterations > 24)
			throw invalid();
		List<EvalVariant> grid = new ArrayList<>();
		String id = UUID.randomUUID().toString();
		for (int index = 0; index < size; index++) {
			int stride = size;
			List<Choice> choices = new ArrayList<>();
			StringBuilder label = new StringBuilder(name);
			for (EvalLayerDTO layer : layers) {
				stride /= layer.models().size() * layer.prompts().size();
				int m = index / stride / layer.prompts().size() % layer.models().size();
				int p = index / stride % layer.prompts().size();
				EvalModelDTO model = layer.models().get(m);
				choices.add(new Choice(layer.block(), model, layer.prompts().get(p), m + 1, p + 1));
				label.append(" · ");
				if (layers.size() == 1)
					label.append("模型 ")
						.append(m + 1)
						.append(" ")
						.append(model.model())
						.append(" V")
						.append(model.providerVersion())
						.append(" · 提示词 ")
						.append(p + 1);
				else
					label.append(layer.block(), 0, Math.min(16, layer.block().length()))
						.append(" M")
						.append(m + 1)
						.append("/P")
						.append(p + 1);
			}
			grid.add(new EvalVariant(id, label.toString(), List.copyOf(choices)));
		}
		return List.copyOf(grid);
	}

	/** 将可供对比的参数与运行时使用的提示词分离。 */
	List<EvalParameterDTO> parameters() {
		return this.choices.stream()
			.map(c -> new EvalParameterDTO(c.block(), c.model().model(), c.model().providerId(),
					c.model().providerVersion(), c.modelNumber(), c.promptNumber()))
			.toList();
	}

	/** 任何不存在或非模型的步骤使整组参数无效。 */
	AiLogicDefinitionDTO apply(AiLogicDefinitionDTO definition) {
		List<AiLogicBlockDTO> blocks = new ArrayList<>(definition.blocks());
		for (Choice choice : this.choices) {
			int index = 0;
			while (index < blocks.size() && !blocks.get(index).name().equals(choice.block()))
				index++;
			if (index == blocks.size() || !"LLM".equals(blocks.get(index).kind()))
				throw new BusinessException(422, "EVAL_GRID_BLOCK", "请指定该发布版中存在的模型步骤");
			EvalModelDTO model = choice.model();
			blocks.set(index, new AiLogicBlockDTO(choice.block(), "LLM", choice.prompt(), model.providerId(),
					model.providerVersion(), model.model(), blocks.get(index).bindings()));
		}
		return new AiLogicDefinitionDTO(definition.name(), definition.description(), definition.inputs(), blocks,
				definition.output(), definition.outputType());
	}

	/** 不回显模型配置或提示词。 */
	private static BusinessException invalid() {
		return new BusinessException(422, "EVAL_GRID", "请选择不同的模型步骤和 2 至 6 个不同组合，总执行次数不得超过 24 次");
	}

	/** 同一个模型块的模型与提示词取值。 */
	record Choice(String block, EvalModelDTO model, String prompt, int modelNumber, int promptNumber) {
		@Override
		public String toString() {
			return "Choice[redacted]";
		}
	}

	@Override
	public String toString() {
		return "EvalVariant[redacted]";
	}
}
