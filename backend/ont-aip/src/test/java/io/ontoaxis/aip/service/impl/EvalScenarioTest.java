package io.ontoaxis.aip.service.impl;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import io.ontoaxis.aip.dto.EvalScenarioChangeDTO;
import io.ontoaxis.aip.dto.AiLogicEditDTO;
import io.ontoaxis.aip.dto.EvalScenarioDTO;
import io.ontoaxis.aip.dto.EvalScenarioEditDTO;
import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证目标之间的准备状态隔离、操作有效性和调试摘要边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EvalScenarioTest {

	@Test
	void ontologyUsesOnlyTrustedOrderedChanges() {
		var expected = new EvalScenarioEditDTO("EDIT", "ship", Map.of("status", "已发货", "$objectId", "order"));
		var scenario = EvalScenario.prepare(new EvalScenarioDTO(List.of(), Map.of(), List.of(expected), "ONTOLOGY"));
		var edit = new AiLogicEditDTO("ship", "a", "发货", "EDIT", "order", "", "", Map.of(),
				Map.of("status", "已发货", "address", "私有地址"));
		assertThat(scenario.evaluateEdits(List.of(edit))).isTrue();
		assertThat(JSON.writeValueAsString(scenario.changes())).doesNotContain("address", "私有地址", "已发货", "order");
		assertThat(scenario.evaluateEdits(List.of(edit, edit))).isFalse();
		assertThat(scenario.evaluateEdits(List.of())).isFalse();
		assertThatThrownBy(() -> scenario.evaluate(JSON.writeValueAsString(List.of(expected))))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> EvalScenario
			.prepare(new EvalScenarioDTO(List.of(CREATE), Map.of(), List.of(expected), "ONTOLOGY")))
			.isInstanceOf(BusinessException.class);
	}

	private static final JsonMapper JSON = new JsonMapper();

	private static final EvalScenarioEditDTO CREATE = new EvalScenarioEditDTO("CREATE", "Order/1",
			Map.of("status", "待发货", "note", "本地样本"));

	private static final EvalScenarioEditDTO EDIT = new EvalScenarioEditDTO("EDIT", "Order/1", Map.of("status", "发货"));

	private static final EvalScenarioEditDTO DELETE = new EvalScenarioEditDTO("DELETE", "Order/1", Map.of());

	private static final EvalScenarioDTO SCENARIO = new EvalScenarioDTO(List.of(CREATE, EDIT),
			Map.of("state", "Order/1.status", "note", "Order/1.note"), List.of(DELETE));

	@Test
	void separatesTargetsIterationsAndPrintedValues() {
		var first = EvalScenario.prepare(SCENARIO);
		var second = EvalScenario.prepare(SCENARIO);
		assertThat(first.inputs()).isEqualTo(Map.of("state", "发货", "note", "本地样本"));
		String answer = JSON.writeValueAsString(List.of(DELETE));
		assertThat(first.evaluate(answer)).isTrue();
		assertThat(second.changes()).isEmpty();
		assertThat(second.inputs()).isEqualTo(first.inputs());
		assertThat(second.evaluate(answer)).isTrue();
		assertThat(first.changes()).containsExactly(new EvalScenarioChangeDTO("DELETE", "Order/1", List.of()));
		assertThat(SCENARIO.toString()).doesNotContain("本地样本");
		assertThat(CREATE.toString()).doesNotContain("本地样本");
		assertThatThrownBy(() -> first.inputs().clear()).isInstanceOf(UnsupportedOperationException.class);
		assertThatThrownBy(() -> first.changes().clear()).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void requiresExactOrderedOperationsEvenIfFinalStatesMatch() {
		var scenario = EvalScenario.prepare(new EvalScenarioDTO(List.of(), Map.of(), List.of(CREATE, EDIT, DELETE)));
		assertThat(scenario.evaluate(JSON.writeValueAsString(List.of(CREATE, EDIT, DELETE)))).isTrue();
		assertThat(scenario.evaluate(JSON.writeValueAsString(List.of(CREATE, DELETE)))).isFalse();
		assertThat(scenario.evaluate("[]")).isFalse();
		assertThat(scenario.evaluate(JSON.writeValueAsString(List.of(CREATE, EDIT, DELETE, CREATE)))).isFalse();
		assertThat(scenario.evaluate(JSON.writeValueAsString(
				List.of(CREATE, new EvalScenarioEditDTO("EDIT", "Order/1", Map.of("status", "取消")), DELETE))))
			.isFalse();
	}

	@Test
	void hidesUnknownNamesAndAllValuesInHistory() {
		var scenario = EvalScenario.prepare(SCENARIO);
		assertThat(scenario.evaluate("""
				[{"operation":"CREATE","object":"Order/secret","properties":{"status":"confidential"}},
				 {"operation":"EDIT","object":"Order/1","properties":{"status":"confidential","secret":"unknown"}}]
				""")).isFalse();
		assertThat(scenario.changes()).containsExactly(new EvalScenarioChangeDTO("CREATE", "***", List.of("***")),
				new EvalScenarioChangeDTO("EDIT", "Order/1", List.of("***", "status")));
		assertThat(JSON.writeValueAsString(scenario.changes())).doesNotContain("secret", "confidential", "unknown");
	}

	@Test
	void rejectsInvalidBindingsAndTransitionsBeforeTargetInvocation() {
		for (var config : List.of(new EvalScenarioDTO(List.of(CREATE, DELETE), SCENARIO.inputs(), List.of(CREATE)),
				new EvalScenarioDTO(List.of(CREATE), Map.of("x", "Order/1.unknown"), List.of(EDIT)),
				new EvalScenarioDTO(List.of(CREATE, CREATE), Map.of(), List.of(EDIT)),
				new EvalScenarioDTO(List.of(CREATE), Map.of(), List.of(DELETE, EDIT)),
				new EvalScenarioDTO(List.of(CREATE), Map.of(), List.of(CREATE)),
				new EvalScenarioDTO(List.of(CREATE), Map.of(), List.of()),
				new EvalScenarioDTO(List.of(CREATE), Map.of(), Collections.nCopies(13, EDIT)))) {
			assertThatThrownBy(() -> EvalScenario.prepare(config)).isInstanceOfSatisfying(BusinessException.class,
					error -> assertThat(error.code()).isEqualTo("EVAL_SCENARIO_INVALID"));
		}
	}

	@Test
	void rejectsInvalidResponsesWithoutPartialChangesOrRawFailure() {
		var scenario = EvalScenario.prepare(SCENARIO);
		for (String invalid : List.of("not-json", "[] true", "{}", "a".repeat(64001),
				JSON.writeValueAsString(Collections.nCopies(13, EDIT)), JSON.writeValueAsString(List.of(DELETE, EDIT)),
				JSON.writeValueAsString(List.of(CREATE)), """
						[{"operation":"EDIT","object":"Order/1","properties":{"status":1}}]
						""", """
						[{"operation":"EDIT","object":"Order/1","properties":{"status":"secret","status":"conflict"}}]
						""", """
						[{"operation":"DELETE","object":"Order/1","properties":{},"extra":"secret"}]
						""", """
						[{"operation":"DELETE","object":"Order/1","properties":{"secret":"data"}}]
						""", """
						[{"operation":"CREATE","object":"../secret","properties":{"name":"secret"}}]
						""")) {
			assertThat(scenario.evaluate(JSON.writeValueAsString(List.of(DELETE)))).isTrue();
			assertThatThrownBy(() -> scenario.evaluate(invalid)).isInstanceOfSatisfying(BusinessException.class,
					error -> {
						assertThat(error.code()).isEqualTo("EVAL_SCENARIO_OUTPUT");
						assertThat(error.getMessage()).doesNotContain("secret");
					});
			assertThat(scenario.changes()).isEmpty();
		}
	}

}
