package io.ontoaxis.workshop.service.impl;

import java.util.List;
import java.util.Map;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerFunctionDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 核对多函数版本替换边界，防止同名动作或助手版本被误改。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class BranchFunctionReferencesTest {

	private final BranchFunctionReferences references = new BranchFunctionReferences((id, version) -> switch (id) {
		case "first" -> version == 1 ? 3L : version;
		case "second" -> 5L;
		default -> version;
	});

	@Test
	void changesMainAndAdditionalLayersWithoutTouchingAction() {
		var primary = new WorkshopLayerFunctionDTO("first", 1, Map.of("x", "sample"));
		var secondary = new WorkshopLayerFunctionDTO("second", 4, Map.of());
		var layer = new WorkshopLayerDTO("追加", "", List.of(), "", "", "", "", null, secondary);
		var analysis = new WorkshopAnalysisDTO("", "", "", null, List.of(), null, null, null, null, List.of(layer),
				null, null, primary);
		var chart = new WorkshopWidgetDTO("chart", "图", "XY", "", List.of(), "", "", 0, Map.of(), List.of(), null,
				List.of(), analysis, "");
		var action = new WorkshopWidgetDTO("edit", "编辑", "ACTION", "", List.of(), "", "first", 1, Map.of());
		var section = new WorkshopSectionDTO("area", "分区", 1, List.of(chart, action));
		var page = new WorkshopPageDTO("page", "首页", List.of(section));
		var draft = new WorkshopDefinitionDTO("应用", "", List.of(), List.of(page));
		var widgets = references.workshop(draft).pages().getFirst().sections().getFirst().widgets();
		assertThat(widgets.getFirst().analysis().function().version()).isEqualTo(3);
		assertThat(widgets.getFirst().analysis().function().bindings()).isEqualTo(primary.bindings());
		assertThat(widgets.getFirst().analysis().layers().getFirst().function().version()).isEqualTo(5);
		assertThat(widgets.getLast()).isEqualTo(action);
		assertThat(primary.version()).isOne();
	}

	@Test
	void changesOnlyMatchingFunctionVersionsForLegacyRulesAndSteps() {
		var legacy = rule(List.of());
		assertThat(references.automation(legacy).functionRelease()).isEqualTo(3);
		var agent = step("AGENT", 1);
		var other = step("FUNCTION", 2);
		var steps = references.automation(rule(List.of(agent, step("FUNCTION", 1), other))).steps();
		assertThat(steps).containsExactly(agent, step("FUNCTION", 3), other);
	}

	private AutomationDefinitionDTO rule(List<AutomationStepDTO> steps) {
		return new AutomationDefinitionDTO("规则", "", "TIME", "", "TIME", "EVERY", "", "ALWAYS", "",
				steps.isEmpty() ? "first" : "", steps.isEmpty() ? 1 : 0, Map.of(), false, "", 0, Map.of(), "", null, 0,
				steps);
	}

	private AutomationStepDTO step(String kind, long version) {
		return new AutomationStepDTO(kind, kind, kind, "first", version, Map.of(), false, "", List.of(), "", "", false);
	}

}
