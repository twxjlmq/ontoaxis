package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentStepDTO;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 工具断言只考虑主动调用。测试问题和答案不得进入历史结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AgentEvalServiceTest {

	/** 同名的模型、上下文和知识步骤不能替代主动调用，禁用的工具也不能漏判。 */
	@Test
	void checksOnlyInvokedTools() {
		var rule = new AgentEvalCaseDTO("问题", "答案", "查询", "禁用", false);
		for (String kind : List.of("MODEL", "WIKI", "OBJECT_SET", "CONTEXT_FUNCTION")) {
			var automatic = AgentEvalCriteria.evaluate(rule, answer(kind, "查询"), 1, 1, 1);
			assertThat(automatic.toolsMatched()).isFalse();
			assertThat(automatic.status()).isEqualTo("FAILED");
		}
		var called = AgentEvalCriteria.evaluate(rule, answer("FUNCTION", "查询"), 1, 1, 1);
		assertThat(called.status()).isEqualTo("PASSED");
		assertThat(called.steps()).containsExactly("MODEL", "FUNCTION");
		assertThat(called.modelCalls()).isOne();
		var forbidden = new AgentEvalCaseDTO("问题", "答案", "", "查询", false);
		assertThat(AgentEvalCriteria.evaluate(forbidden, answer("OBJECT", "查询"), 1, 1, 1).toolsMatched()).isFalse();
	}

	/** 文本命中不能替代来源。 */
	@Test
	void requiresEvidence() {
		var rule = new AgentEvalCaseDTO("问题", "答案", "", "", true);
		var result = AgentEvalCriteria.evaluate(rule, answer("LINK", "关联"), 3, 1, 1);
		assertThat(result.citationMatched()).isFalse();
		assertThat(result.answerMatched()).isTrue();
		assertThat(result.status()).isEqualTo("FAILED");
	}

	/**
	 * @return 含模型步骤和一个可配置步骤的回答
	 */
	private AgentAnswerDTO answer(String kind, String name) {
		return new AgentAnswerDTO("request", "答案",
				List.of(new AgentStepDTO("MODEL", "模型", 1), new AgentStepDTO(kind, name, 1)), List.of(), List.of(),
				Map.of(), "", 0, Map.of());
	}

}
