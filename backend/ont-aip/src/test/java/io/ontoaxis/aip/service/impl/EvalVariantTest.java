package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.EvalLayerDTO;
import io.ontoaxis.aip.dto.EvalModelDTO;
import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 多步骤网格实验保持原始发布定义与执行预算。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EvalVariantTest {

	private final List<EvalModelDTO> models = List.of(new EvalModelDTO("source", 1, "model"));

	private final EvalLayerDTO first = new EvalLayerDTO("first", models, List.of("指令一", "指令二"));

	private final EvalLayerDTO second = new EvalLayerDTO("second", models, List.of("指令三", "指令四"));

	@Test
	void appliesGridInDisplayOrderWithoutChangingBindings() {
		var a = new AiLogicBlockDTO("first", "LLM", "初始", "id", 1, "model", Map.of());
		var b = new AiLogicBlockDTO("second", "LLM", "初始", "id", 1, "model", Map.of("first", "first"));
		var definition = new AiLogicDefinitionDTO("实验", "", List.of(), List.of(a, b), "second", "STRING");
		var grid = EvalVariant.grid("测试", List.of(first, second), 2, 3);
		assertThat(grid).hasSize(4);
		assertThat(grid.stream().map(EvalVariant::experimentId).distinct()).hasSize(1);
		assertThat(grid.stream().map(EvalVariant::label).distinct()).hasSize(4)
			.allMatch(label -> !label.contains("指令"));
		assertThat(grid.stream().map(v -> v.apply(definition).blocks().stream().map(AiLogicBlockDTO::prompt).toList()))
			.containsExactly(List.of("指令一", "指令三"), List.of("指令一", "指令四"), List.of("指令二", "指令三"),
					List.of("指令二", "指令四"));
		assertThat(grid.getLast().apply(definition).blocks().getLast().bindings()).isEqualTo(b.bindings());
		assertThat(definition.blocks()).containsExactly(a, b);
	}

	@Test
	void rejectsRepeatedBlocksAndWorkOverBudget() {
		assertThatThrownBy(() -> EvalVariant.grid("重复", List.of(first, first), 1, 1))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> EvalVariant.grid("过量", List.of(first, second), 3, 3))
			.isInstanceOf(BusinessException.class);
	}

}
