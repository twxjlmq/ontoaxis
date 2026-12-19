package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AgentStepDTO;
import io.ontoaxis.aip.dto.ChatReferenceDTO;
import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 逐次检查评估指标、工具顺序及同一文档的页码。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AgentEvalCriteriaTest {

	private static final String DOC = "735a6c95-7156-4b0a-9bd7-134843a670f5";

	private AgentAnswerDTO reply(String text) {
		return new AgentAnswerDTO("request", text,
				List.of(new AgentStepDTO("WIKI", "知识 1", 0, 3), new AgentStepDTO("WIKI", "知识 2", 0, 9),
						new AgentStepDTO("FUNCTION", "first", 1), new AgentStepDTO("MODEL", "test", 2),
						new AgentStepDTO("OBJECT", "second", 1)),
				List.of(new ChatReferenceDTO(DOC, 1), new ChatReferenceDTO("other", 1)), List.of(), Map.of(), "", 0,
				Map.of());
	}

	private AgentEvalCaseDTO rule(String mode, String target, Double threshold) {
		return new AgentEvalCaseDTO("问题", target, "", "", false, mode, true, true, threshold, List.of(), "", 0, null,
				null);
	}

	@Test
	void comparesFullTextAndUnicodeScores() {
		var exact = rule("EXACT", "a b", null);
		assertThat(AgentEvalCriteria.evaluate(exact, reply(" A\nB "), 12, 4, 2).answerMatched()).isTrue();
		var regex = rule("REGEX", "[0-9]+", null);
		assertThat(AgentEvalCriteria.evaluate(regex, reply("x123"), 1, 1, 1).answerMatched()).isFalse();
		assertThat(AgentEvalCriteria.evaluate(regex, reply("123"), 1, 1, 1).answerMatched()).isTrue();
		var edits = AgentEvalCriteria.evaluate(rule("LEVENSHTEIN", "你好", 1d), reply("你😀好"), 1, 1, 1);
		assertThat(edits.score()).isEqualTo(1);
		assertThat(edits.answerMatched()).isTrue();
		var f1 = AgentEvalCriteria.evaluate(rule("ROUGE1", "订单订单", 0.8d), reply("订单"), 1, 1, 1);
		assertThat(f1.score()).isEqualTo(2.0 / 3);
		assertThat(f1.answerMatched()).isFalse();
	}

	@Test
	void usesMatchingDocumentAndOrderedCalls() {
		var rule = new AgentEvalCaseDTO("测试", "", "first", "", true, "NONE", false, false, null,
				List.of("first", "second"), DOC, 3, null, null);
		AgentEvalCriteria.validate(rule);
		var result = AgentEvalCriteria.evaluate(rule, reply("private"), 2, 4, 2);
		assertThat(result.status()).isEqualTo("PASSED");
		assertThat(result.caseNumber()).isEqualTo(4);
		assertThat(result.iteration()).isEqualTo(2);
		assertThat(result.toString()).doesNotContain("private");
		var reverse = new AgentEvalCaseDTO("测试", "", "", "", true, "NONE", false, false, null,
				List.of("second", "first"), DOC, 9, null, null);
		var miss = AgentEvalCriteria.evaluate(reverse, reply(""), 1, 1, 1);
		assertThat(miss.citationMatched()).isFalse();
		assertThat(miss.toolsMatched()).isFalse();
	}

	@Test
	void rejectsInvalidChecksBeforeInvocation() {
		for (var invalid : List.of(rule("REGEX", "[", null), rule("NONE", "", null), rule("ROUGE1", "abc", 1.5),
				rule("LEVENSHTEIN", "abc", 0.5), rule("BAD", "x", null))) {
			assertThatThrownBy(() -> AgentEvalCriteria.validate(invalid)).isInstanceOf(BusinessException.class);
		}
	}

	@Test
	void localRejectionKeepsTraceButDoesNotCountAsModelUsage() {
		var sent = new AgentSpanDTO(1, 0, "MODEL", "model", 0, 1, "SUCCEEDED", "", List.of(), "", 0, null, null);
		var rejected = new AgentSpanDTO(2, 0, "MODEL", "model", 1, 1, "FAILED", "AGENT_INPUT", List.of(), "", 0, null,
				null);
		var judge = new AgentSpanDTO(1, 0, "JUDGE", "model", 0, 1, "FAILED", "MODEL_INPUT", List.of(), "", 0, null,
				null);
		assertThat(AgentEvalCriteria.modelCalls(List.of(sent, rejected), judge)).isOne();
		assertThat(AgentEvalCriteria.caseFailure(new BusinessException(422, "AGENT_INPUT", "超长"))).isTrue();
	}

}
