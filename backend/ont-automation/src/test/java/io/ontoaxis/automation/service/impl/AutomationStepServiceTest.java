package io.ontoaxis.automation.service.impl;

import java.util.List;
import java.util.Map;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.dto.AutomationStepStateDTO;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 审批恢复时沿所有步骤条件和绑定追溯依赖，不让过期数据经中间步骤绕过授权。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AutomationStepServiceTest {

	@Test
	void keepsTransitiveReferencesOnlyWhileNeeded() {
		var source = step("source", "$set", "");
		var branch = step("condition", "$field.balance", "");
		var derived = step("output", "$step.source", "condition");
		var consumed = step("unused", "$all.type", "");
		var sink = step("sink", "$step.output", "");
		var rule = new AutomationDefinitionDTO("恢复", "", "OBJECT_SET", "type", "SET", "EVERY", "", "ALWAYS", "", "", 0,
				Map.of(), false, "", 0, Map.of(), "", null, 0, List.of(source, branch, derived, consumed, sink));
		var states = List.of(done(1), done(2), done(3), done(4),
				new AutomationStepStateDTO(5, "next", "READY", null, null));
		assertThat(AutomationStepService.requiredOutputs(rule, states)).containsExactlyInAnyOrder("output", "condition",
				"source");
		assertThat(AutomationStepService.requiredOutputs(rule, List.of(done(1), done(2), done(3), done(4), done(5))))
			.isEmpty();
	}

	private AutomationStepDTO step(String key, String value, String condition) {
		return new AutomationStepDTO(key, key, "FUNCTION", "function", 2, Map.of("input", value), false, "", List.of(),
				condition, "", false);
	}

	private AutomationStepStateDTO done(int index) {
		return new AutomationStepStateDTO(index, "step" + index, "SUCCEEDED", "value", null);
	}

}
