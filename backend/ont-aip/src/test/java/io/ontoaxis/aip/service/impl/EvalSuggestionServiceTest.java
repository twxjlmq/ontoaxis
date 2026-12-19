package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import io.ontoaxis.aip.dto.EvalModelDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 评估建议只允许单次、有界、明确授权的生成，不能由模型增加目标或切换外部裁判。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EvalSuggestionServiceTest {

	private static final EvalModelDTO MODEL = new EvalModelDTO("registered", 2, "model");

	private static final Set<String> AUTHOR = Set.of("aip:agent:read", "aip:logic:read", "aip:logic:update",
			"system:llm-provider:execute");

	private static final List<String> COLUMNS = List.of("input", "expected");

	private static final List<String> EXPECTED = List.of("expected");

	private static final String REPLY = """
			{"cases":[{"name":"好评","values":{"input":"服务很快","expected":"正向"}}],
			"metrics":[{"name":"分类","matchMode":"EXACT","expectedColumn":"expected"}]}
			""";

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("auth", "me", "本人");

	private final AgentAccess access = mock(AgentAccess.class);

	private final TextModelGateway models = mock(TextModelGateway.class);

	private final EvalSuggestionService service = new EvalSuggestionService(this.access, this.models);

	@Test
	void onlyConfirmedFieldsAreSentOnceAndNoBehaviorIsInferredFromTheReply() {
		when(this.access.evaluationPermissions(this.actor)).thenReturn(AUTHOR);
		var calls = new AtomicInteger();
		when(this.models.open(eq("registered"), eq(2L), eq("model"), anyString())).thenReturn(data -> {
			calls.incrementAndGet();
			assertThat(data).isEqualTo(Map.of("columns", "[\"input\",\"expected\"]", "expectedColumns",
					"[\"expected\"]", "instructions", "情感分类", "caseCount", "1", "metricCount", "1"));
			return REPLY;
		});
		var result = this.service.suggest(this.actor, MODEL, COLUMNS, EXPECTED, "情感分类", 1, 1, true);
		assertThat(calls.get()).isOne();
		assertThat(result.cases().getFirst().values()).containsEntry("expected", "正向");
		assertThat(result.cases().getFirst().scenario()).isNull();
		assertThat(result.metrics().getFirst().grader()).isNull();
		assertThat(result.metrics().getFirst().targets()).isEmpty();
	}

	@Test
	void rejectsMissingPermissionOrConsentAndUnexpectedColumnsBeforeOpeningModel() {
		when(this.access.evaluationPermissions(this.actor)).thenReturn(Set.of("aip:agent:read"), AUTHOR);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, COLUMNS, EXPECTED, "test", 1, 1, true))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, COLUMNS, EXPECTED, "test", 1, 1, false))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, COLUMNS, List.of("other"), "test", 1, 1, true))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(this.models);
	}

	@Test
	void revokedAccessDiscardsReply() {
		when(this.access.evaluationPermissions(this.actor)).thenReturn(AUTHOR, Set.of("aip:agent:read"));
		when(this.models.open(eq("registered"), eq(2L), eq("model"), anyString())).thenReturn(data -> REPLY);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, COLUMNS, EXPECTED, "test", 1, 1, true))
			.isInstanceOf(BusinessException.class);
	}

	@Test
	void rejectsMalformedOrUnrequestedFieldsAndOperations() {
		for (var reply : List.of(REPLY + "{}", REPLY.replace("好评", ""), REPLY.replace("\"input\"", "\"extra\""),
				REPLY.replace("\"服务很快\"", "true"), REPLY.replace("EXACT", "FUNCTION"), REPLY.replace("EXACT", "JUDGE"),
				REPLY.replace("EXACT", "ROUGE1"), REPLY.replace("EXACT", "REGEX"),
				REPLY.replace("\"cases\"", "\"cases\":[],\"cases\""),
				REPLY.replace("\"values\"", "\"scenario\":{},\"values\""),
				REPLY.replace("\"metrics\"", "\"targets\":[],\"metrics\""),
				REPLY.replace("\"expectedColumn\":\"expected\"", "\"expectedColumn\":\"input\"")))
			assertThatThrownBy(() -> EvalSuggestions.parse(reply, COLUMNS, EXPECTED, 1, 1))
				.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> EvalSuggestions.parse(REPLY, COLUMNS, EXPECTED, 2, 1))
			.isInstanceOf(BusinessException.class);
	}

	@Test
	void metricsOnlyStillCheckThresholds() {
		var reply = """
				{"cases":[],"metrics":[{"name":"相似度","matchMode":"ROUGE1","expectedColumn":"expected","threshold":0.7}]}
				""";
		assertThat(EvalSuggestions.parse(reply, COLUMNS, EXPECTED, 0, 1).metrics().getFirst().threshold())
			.isEqualTo(0.7);
		assertThatThrownBy(() -> EvalSuggestions.parse(reply.replace("0.7", "2"), COLUMNS, EXPECTED, 0, 1))
			.isInstanceOf(BusinessException.class);
	}

}
