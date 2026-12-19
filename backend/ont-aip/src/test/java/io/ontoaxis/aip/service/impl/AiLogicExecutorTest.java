package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.aip.dto.AgentDetailDTO;
import io.ontoaxis.aip.dto.AgentFunctionDTO;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.AiLogicStepDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.aip.service.AgentFunctionGateway;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.service.WikiService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * AI 函数的静态引用、授权重查、外发字段和结构化输出契约。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AiLogicExecutorTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "执行人");

	private final TextModelGateway models = mock(TextModelGateway.class);

	private final AgentFunctionGateway agents = mock(AgentFunctionGateway.class);

	private final AgentService definitions = mock(AgentService.class);

	private final LogicCatalogReader catalog = mock(LogicCatalogReader.class);

	private final FunctionRegistry functions = mock(FunctionRegistry.class);

	private final WikiService wiki = mock(WikiService.class);

	private final AiLogicExecutor executor = new AiLogicExecutor(mock(AgentAccess.class), models, agents, definitions,
			functions, catalog, wiki, mock(), mock());

	/** 所有步骤按顺序执行。模型和助手只收到显式绑定的值。 */
	@Test
	void runsAllBlocksWithScopedInputs() {
		var article = new WikiDefinitionDTO("规则", "", "RULE",
				"【PDF 原件 00000000-0000-0000-0000-000000000001】\n" + "订单摘要", List.of(), "", "", "", "", List.of());
		when(wiki.citation(actor, "article", 3)).thenReturn(new WikiDetailDTO(null, article, null));
		when(models.open("provider", 0, "demo", "摘要")).thenReturn(values -> {
			assertThat(values).containsExactlyEntriesOf(Map.of("source", "规则\n订单摘要"));
			return "结论";
		});
		mockFunction("NUMBER");
		when(functions.execute(actor, "logic", 5, Map.of("n", "2"), LogicCaller.AIP))
			.thenReturn(new LogicResultDTO(null, "4", List.of(), List.of()));
		when(agents.describe(actor, "agent", 4)).thenReturn(new AgentFunctionDTO(4, true, List.of("context")));
		var assistant = new AgentDefinitionDTO("助手", "", "", "问答", "", 0.0, "provider", 0L, "demo", List.of(),
				List.of(), List.of(), List.of());
		when(definitions.detail(actor, "agent", 4)).thenReturn(new AgentDetailDTO(null, assistant));
		when(agents.invoke(eq(actor), eq("agent"), any())).thenAnswer(call -> {
			AgentRunDTO input = call.getArgument(2);
			assertThat(input.question()).isEqualTo("结论");
			assertThat(input.release()).isEqualTo(4);
			assertThat(input.variables()).containsExactlyEntriesOf(Map.of("context", "4"));
			assertThat(input.confirmed()).isTrue();
			assertThat(input.keepHistory()).isFalse();
			assertThat(input.history()).isEmpty();
			assertThat(input.objectFields()).isEmpty();
			return new AgentAnswerDTO(input.requestId(), "true", List.of(), List.of(), List.of(), Map.of(), "", 0,
					Map.of());
		});
		var blocks = List.of(variable("quantity", "2"),
				new AiLogicBlockDTO("source", "WIKI", "", "article", 3, "", Map.of()),
				new AiLogicBlockDTO("summary", "LLM", "摘要", "provider", 0, "demo", Map.of("source", "source")),
				new AiLogicBlockDTO("score", "FUNCTION", "", "logic", 5, "", Map.of("n", "quantity")),
				new AiLogicBlockDTO("review", "AGENT", "", "agent", 4, "",
						Map.of("question", "summary", "context", "score")),
				new AiLogicBlockDTO("result", "CONDITION", "true", "", 0, "",
						Map.of("test", "review", "yes", "score", "no", "quantity")));
		var program = new AiLogicDefinitionDTO("订单", "", List.of("privateInput"), blocks, "result", "NUMBER");
		var checks = new AtomicInteger();
		var result = executor.executeDefinition(actor, program, Map.of("privateInput", "不得外发"),
				checks::incrementAndGet);
		assertThat(result.value()).isEqualTo("4");
		assertThat(result.steps()).extracting(AiLogicStepDTO::value)
			.containsExactly("2", "规则\n订单摘要", "结论", "4", "true", "4");
		assertThat(checks.get()).isEqualTo(7);
		assertThat(result.toString()).doesNotContain("订单摘要");
	}

	/** 未声明、向后引用、重名及超过外发上限的步骤均在调用前失败。 */
	@Test
	void validatesBeforeAccessingResources() {
		var self = new AiLogicBlockDTO("result", "LLM", "摘要", "provider", 0, "demo", Map.of("result", "result"));
		var repeated = List.of(variable("result", "a"), variable("result", "b"));
		var costly = IntStream.range(0, 5).mapToObj(index -> model("call" + index)).toList();
		for (var blocks : List.of(List.of(self), repeated, costly)) {
			var program = new AiLogicDefinitionDTO("测试", "", List.of(), blocks, blocks.getLast().name(), "STRING");
			assertThatThrownBy(() -> executor.validate(actor, program)).isInstanceOf(BusinessException.class);
		}
		assertThatThrownBy(() -> executor.executeDefinition(actor, program(model("result"), "STRING"),
				Map.of("extra", "x"), () -> {
				}))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(models);
	}

	/** 只读函数只允许绑定标量，助手必须启用指定发布版本。 */
	@Test
	void rejectsUnsupportedSignatures() {
		mockFunction("NUMBER_LIST");
		var function = new AiLogicBlockDTO("score", "FUNCTION", "", "logic", 5, "", Map.of("n", "value"));
		var program = new AiLogicDefinitionDTO("测试", "", List.of("value"), List.of(function), "score", "STRING");
		assertThatThrownBy(() -> executor.validate(actor, program)).isInstanceOf(BusinessException.class);
		verifyNoInteractions(functions);
		var agent = new AiLogicBlockDTO("reply", "AGENT", "", "agent", 4, "", Map.of("question", "value"));
		var disabled = new AiLogicDefinitionDTO("测试", "", List.of("value"), List.of(agent), "reply", "STRING");
		when(agents.describe(actor, "agent", 4)).thenReturn(new AgentFunctionDTO(4, false, List.of()));
		assertThatThrownBy(() -> executor.validate(actor, disabled)).isInstanceOfSatisfying(BusinessException.class,
				failure -> assertThat(failure.code()).isEqualTo("AGENT_FUNCTION_DISABLED"));
	}

	/** 撤权发生在最后一次模型请求期间，也不能返回已经得到的步骤值。 */
	@Test
	void rechecksDependenciesBeforeReturning() {
		var calls = new AtomicInteger();
		when(models.open("provider", 0, "demo", "摘要")).thenReturn(values -> {
			calls.incrementAndGet();
			when(models.open("provider", 0, "demo", "摘要")).thenThrow(new BusinessException(403, "DENIED", "已撤权"));
			return "禁止交付";
		});
		assertThatThrownBy(() -> executor.executeDefinition(actor, program(model("result"), "STRING"), Map.of(), () -> {
		})).isInstanceOf(BusinessException.class).hasMessage("已撤权");
		assertThat(calls.get()).isOne();
	}

	/** 递归调用仅中断当前请求，不影响后续合法调用。 */
	@Test
	void preventsNestedRuns() {
		var program = program(variable("active", "true"), "BOOLEAN");
		assertThatThrownBy(() -> executor.executeDefinition(actor, program, Map.of(),
				() -> executor.executeDefinition(actor, program, Map.of(), () -> {
				})))
			.isInstanceOfSatisfying(BusinessException.class,
					failure -> assertThat(failure.code()).isEqualTo("AI_LOGIC_NESTED"));
		assertThat(executor.executeDefinition(actor, program, Map.of(), () -> {
		}).value()).isEqualTo("true");
	}

	/** 生成的 JSON 必须是单个值，数值和布尔不能用字符串替代。 */
	@Test
	void validatesFinalOutput() {
		for (String value : List.of("", "文本", "{\"n\":1,\"n\":2}", "[1] [2]")) {
			var program = program(variable("result", value), "JSON");
			assertThatThrownBy(() -> executor.executeDefinition(actor, program, Map.of(), () -> {
			})).isInstanceOf(BusinessException.class);
		}
		for (String type : List.of("NUMBER", "BOOLEAN")) {
			var program = program(variable("result", "\"1\""), type);
			assertThatThrownBy(() -> executor.executeDefinition(actor, program, Map.of(), () -> {
			})).isInstanceOf(BusinessException.class);
		}
		var valid = program(variable("result", "{\"ok\":true}"), "JSON");
		assertThat(executor.executeDefinition(actor, valid, Map.of(), () -> {
		}).value()).isEqualTo("{\"ok\":true}");
	}

	private void mockFunction(String type) {
		var definition = new LogicDefinitionDTO("score", "评分", "", List.of(new LogicInputDTO("n", type, "")), List.of(),
				"NUMBER", List.of());
		when(catalog.detail(actor, "logic", 5)).thenReturn(new LogicDetailDTO(null, definition));
	}

	private AiLogicDefinitionDTO program(AiLogicBlockDTO block, String type) {
		return new AiLogicDefinitionDTO("测试", "", List.of(), List.of(block), block.name(), type);
	}

	private AiLogicBlockDTO variable(String name, String text) {
		return new AiLogicBlockDTO(name, "VARIABLE", text, "", 0, "", Map.of());
	}

	private AiLogicBlockDTO model(String name) {
		return new AiLogicBlockDTO(name, "LLM", "摘要", "provider", 0, "demo", Map.of());
	}

}
