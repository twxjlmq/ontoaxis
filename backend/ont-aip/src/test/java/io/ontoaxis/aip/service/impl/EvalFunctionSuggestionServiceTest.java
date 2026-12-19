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
import io.ontoaxis.logic.service.LogicDraftValidator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 自定义评估函数只生成声明式定义。模型不能决定外发内容、选择对象或绕过作者权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EvalFunctionSuggestionServiceTest {

	private static final EvalModelDTO MODEL = new EvalModelDTO("registered", 2, "model");

	private static final Set<String> AUTHOR = Set.of("aip:agent:read", "aip:agent:update",
			"system:llm-provider:execute", "logic:function:read", "logic:function:create");

	private static final String REPLY = """
			{"code":"PriceDelta","name":"价差","description":"实际价格减预期价格","blocks":[
			{"name":"diff","operator":"SUBTRACT","arguments":[{"kind":"REF","value":"actual"},{"kind":"REF","value":"expected"}]},
			{"name":"amount","operator":"ROUND","arguments":[{"kind":"REF","value":"diff"},{"kind":"NUMBER","value":"2"}]}],
			"tests":[{"name":"贵一元","inputs":{"actual":"5","expected":"4"},"expected":"1"}]}
			""";

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("auth", "me", "本人");

	private final AgentAccess access = mock(AgentAccess.class);

	private final TextModelGateway models = mock(TextModelGateway.class);

	private final LogicDraftValidator validator = mock(LogicDraftValidator.class);

	private final EvalFunctionSuggestionService service = new EvalFunctionSuggestionService(this.access, this.models,
			this.validator);

	@Test
	void sendsOnlyConfirmedInstructionsAndCompilesTheReturnedPlan() {
		when(this.access.evaluationPermissions(this.actor)).thenReturn(AUTHOR);
		var calls = new AtomicInteger();
		when(this.models.open(eq("registered"), eq(2L), eq("model"), anyString())).thenReturn(fields -> {
			calls.incrementAndGet();
			assertThat(fields)
				.isEqualTo(Map.of("instructions", "实际减预期", "inputType", "NUMBER", "outputType", "NUMBER"));
			return REPLY;
		});
		var definition = this.service.suggest(this.actor, MODEL, "实际减预期", "NUMBER", "NUMBER", true);
		assertThat(calls.get()).isOne();
		assertThat(definition.inputs()).extracting(item -> item.name()).containsExactly("actual", "expected");
		assertThat(definition.blocks()).extracting(item -> item.operator()).containsExactly("SUBTRACT", "ROUND");
		assertThat(definition.tests().getFirst().expected()).isEqualTo("1");
		verify(this.validator).validate(this.actor, definition);
	}

	@Test
	void refusesUnconfirmedOrInvalidRequestsBeforeOpeningTheModel() {
		when(this.access.evaluationPermissions(this.actor)).thenReturn(AUTHOR);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, "比较", null, "BOOLEAN", false))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, "比较", "OBJECT_SET", "BOOLEAN", true))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, "比较", null, "STRING", true))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(this.models, this.validator);
	}

	@Test
	void checksCreatePermissionBeforeAndAfterModelCall() {
		var denied = Set.of("aip:agent:read", "aip:agent:update", "system:llm-provider:execute", "logic:function:read");
		when(this.access.evaluationPermissions(this.actor)).thenReturn(denied, AUTHOR, denied);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, "比较", null, "BOOLEAN", true))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(this.models);
		when(this.models.open(eq("registered"), eq(2L), eq("model"), anyString())).thenReturn(fields -> REPLY);
		assertThatThrownBy(() -> this.service.suggest(this.actor, MODEL, "比较", "NUMBER", "NUMBER", true))
			.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
		verifyNoInteractions(this.validator);
	}

	@Test
	void rejectsScriptsExtraFieldsDuplicateKeysInvalidTypesAndConstantOutputs() {
		for (String value : List.of(REPLY + "{}", REPLY.replace("\"code\":", "\"code\":\"Other\",\"code\":"),
				REPLY.replace("\"code\":", "\"publish\":true,\"code\":"), REPLY.replace("SUBTRACT", "SET_COUNT"),
				REPLY.replace("\"value\":\"2\"", "\"value\":2"),
				REPLY.replace("\"value\":\"actual\"", "\"value\":\"expected\""),
				REPLY.replace("\"kind\":\"NUMBER\"", "\"kind\":\"SCRIPT\""),
				REPLY.replace("\"inputs\":", "\"actionId\":\"write\",\"inputs\":"),
				REPLY.replace("\"actual\":\"5\"", "\"actual\":null"), "x".repeat(8193))) {
			assertThatThrownBy(() -> EvalFunctionDraft.parse(value, "NUMBER", "NUMBER")).isInstanceOfSatisfying(
					BusinessException.class, error -> assertThat(error.code()).isEqualTo("EVAL_FUNCTION_OUTPUT"));
		}
	}

}
