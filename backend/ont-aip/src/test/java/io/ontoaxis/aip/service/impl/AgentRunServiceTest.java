package io.ontoaxis.aip.service.impl;

import java.util.List;
import io.ontoaxis.core.trace.ExecutionTracer;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.aip.dto.AgentDetailDTO;
import io.ontoaxis.aip.dto.AgentObjectCitationDTO;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AgentToolDTO;
import io.ontoaxis.aip.dto.AgentVariableDTO;
import io.ontoaxis.aip.integration.AgentModelGateway;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.service.ActionTypeReader;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.object.service.SavedObjectSetReader;
import io.ontoaxis.wiki.service.WikiService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 逐步执行的授权、模型可见范围和协议边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AgentRunServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "执行人");

	private final AgentService definitions = mock(AgentService.class);

	private final AgentRunStorageService storage = mock(AgentRunStorageService.class);

	private final ObjectInstanceReader objects = mock(ObjectInstanceReader.class);

	private final SavedObjectSetReader savedSets = mock(SavedObjectSetReader.class);

	private final AgentAccess access = mock(AgentAccess.class);

	private final AgentDefinitionDTO definition = new AgentDefinitionDTO("询单", "", "", "处理订单", "", 0.0, "p", 0L, "demo",
			List.of(), List.of(), List.of(new AgentVariableDTO("private", "", "STRING", "secret", false, "", "", 0L)),
			List.of(new AgentToolDTO("OBJECT", "orders", "", "type", 0L)));

	private final AgentRunDTO input = new AgentRunDTO(UUID.randomUUID().toString(), UUID.randomUUID().toString(), 1,
			null, "查订单", List.of(), Map.of(), true, false, Map.of("orders", List.of("amount")), false);

	private static final String QUERY = """
			{"tool":"orders","arguments":{"query":"订单"}}
			""";

	/** 关联工具不会向模型发送任一端点的标题。 */
	@Test
	void onlySendsLinkCountWithoutEndpointTitles() {
		var links = mock(LinkInstanceReader.class);
		var tools = new AgentToolService(access, mock(LogicCatalogReader.class), mock(FunctionRegistry.class), objects,
				links, savedSets, mock(ActionTypeReader.class));
		when(links.instances(actor, "rel", "endpoint", false, false, 1, 1)).thenReturn(new AccessPage<>(List.of(), 6L));
		var tool = new AgentToolDTO("LINK", "linked", "", "rel", 0L);
		assertThat(tools.read(actor, tool, Map.of("objectId", "endpoint"), Map.of(), Map.of(), ""))
			.isEqualTo(Map.of("total", 6L));
	}

	/** 私有变量和未选择的可见字段均不交给模型。 */
	@Test
	void limitsOutboundFields() {
		var answer = runner((settings, prompt, nativeMode) -> data -> {
			assertThat(data.toString()).doesNotContain("secret", "address", "街道", "private-id", "私密标题", "business-key");
			if (!data.containsKey("result1"))
				return QUERY;
			assertThat(data.get("result1")).contains("amount", "18", "total");
			return "总额 18";
		}).runAgent(actor, "a", input);
		assertThat(answer.answer()).isEqualTo("总额 18");
		assertThat(answer.variables()).isEmpty();
		assertThat(answer.steps()).hasSize(3);
		assertThat(answer.objectCitations())
			.containsExactly(new AgentObjectCitationDTO("type", "private-id", "私密标题", "OBJECT", "orders", 7));
		assertThat(answer.objectCitations().toString()).doesNotContain("private-id", "私密标题");
	}

	/**
	 * 同一问题经过两次模型调用和一次工具调用，轨迹包含完整父子关系而不保留业务取值。
	 */
	@Test
	void recordsNestedSpansAndSafeSummaries() {
		var result = runner((settings, prompt, nativeMode) -> data -> data.containsKey("result1") ? "私有答复" : QUERY)
			.runAgent(actor, "a", input);
		ArgumentCaptor<List<AgentSpanDTO>> captured = ArgumentCaptor.captor();
		verify(this.storage).finish(eq(actor), eq("a"), eq(input), eq(result), anyLong(), captured.capture());
		var spans = captured.getValue();
		assertThat(spans).extracting(AgentSpanDTO::kind)
			.containsExactly("AGENT", "CONTEXT", "MODEL_SETUP", "ROUND", "CHECK", "MODEL", "OBJECT", "ROUND", "CHECK",
					"MODEL", "DELIVERY");
		assertThat(spans).extracting(AgentSpanDTO::parentId).containsExactly(0, 1, 1, 1, 4, 4, 4, 1, 8, 8, 1);
		for (var span : spans) {
			assertThat(span.status()).isEqualTo("SUCCEEDED");
			assertThat(span.inputTokens()).isNull();
			assertThat(span.outputTokens()).isNull();
			assertThat(span.elapsedMs()).isNotNegative();
			if (span.parentId() == 0)
				continue;
			var parent = spans.get(span.parentId() - 1);
			assertThat(span.startMs()).isGreaterThanOrEqualTo(parent.startMs());
			assertThat(span.startMs() + span.elapsedMs()).isLessThanOrEqualTo(parent.startMs() + parent.elapsedMs());
		}
		assertThat(spans.get(6).inputs()).containsExactly("query");
		assertThat(new JsonMapper().writeValueAsString(spans)).doesNotContain("私有答复", "订单", "secret", "私密标题",
				"private-id", "business-key");
	}

	/**
	 * 非目录中的工具名来自模型，失败时禁止将该字符串或参数写入诊断。
	 */
	@Test
	void rejectsUndeclaredToolWithoutPersistingIt() {
		var service = runner((settings, prompt, nativeMode) -> data -> """
				{"tool":"私密名称","arguments":{"恶意字段":"私密值"}}
				""");
		assertThatThrownBy(() -> service.runAgent(actor, "a", input)).isInstanceOf(BusinessException.class);
		var spans = failedSpans();
		assertThat(spans.getFirst().errorCode()).isEqualTo("AGENT_REPLY");
		assertThat(spans).filteredOn(span -> span.status().equals("FAILED"))
			.extracting(AgentSpanDTO::kind)
			.contains("ROUND");
		assertThat(new JsonMapper().writeValueAsString(spans)).doesNotContain("私密名称", "恶意字段", "私密值");
	}

	/**
	 * 模型调用抛出非业务异常时，异常原样交付给统一异常处理，不在轨迹暴露上游消息。
	 */
	@Test
	void recordsModelFailureWithoutMessage() {
		var cause = new IllegalStateException("private-upstream-body");
		var service = runner((settings, prompt, nativeMode) -> data -> {
			throw cause;
		});
		assertThatThrownBy(() -> service.runAgent(actor, "a", input)).isSameAs(cause);
		var spans = failedSpans();
		assertThat(spans.getLast().kind()).isEqualTo("MODEL");
		assertThat(spans.getLast().errorCode()).isEqualTo("AGENT_INTERNAL");
		assertThat(new JsonMapper().writeValueAsString(spans)).doesNotContain(cause.getMessage());
	}

	/**
	 * @return 失败补偿实际写入的诊断轨迹
	 */
	private List<AgentSpanDTO> failedSpans() {
		ArgumentCaptor<List<AgentSpanDTO>> captured = ArgumentCaptor.captor();
		verify(this.storage).fail(eq(actor), eq("a"), eq(input.requestId()), anyLong(), any(), captured.capture());
		return captured.getValue();
	}

	/** 只有可见集合生成引用，未选择属性时只允许外发数量。 */
	@Test
	void limitsSetCitationsToVisibleVariables() {
		var service = runner((settings, prompt, nativeMode) -> data -> {
			assertThat(data).containsEntry("/open", "{\"total\":7}").doesNotContainKey("/hidden");
			return "检索完成";
		});
		var summary = new ObjectSetSummaryDTO("saved", "type", "集合", "", "DYNAMIC", 1, null);
		var query = new ObjectQueryDTO("选定范围", List.of(), "", false, 1, 20);
		when(savedSets.detail(actor, "saved", 1)).thenReturn(new SavedObjectSetDTO(summary, query, List.of()));
		var variables = List.of(new AgentVariableDTO("open", "", "OBJECT_SET", "", true, "type", "saved", 1L),
				new AgentVariableDTO("hidden", "", "OBJECT_SET", "", false, "type", "saved", 1L));
		var sets = new AgentDefinitionDTO("查询", "", "", "查询", "", 0.0, "p", 0L, "demo", List.of(), List.of(), variables,
				List.of());
		when(definitions.detail(actor, "a", 1)).thenReturn(new AgentDetailDTO(null, sets));
		var answer = service.runAgent(actor, "a", input);
		assertThat(answer.objectCitations())
			.containsExactly(new AgentObjectCitationDTO("type", "private-id", "私密标题", "OBJECT_SET", "open", 7));
	}

	/**
	 * 自动回写使用完整结果，模型只能看到预览数量，确认后下一轮才应用选定集合。
	 */
	@Test
	void mapsAllResultsAndPreservesExplicitEmptySelection() {
		var service = runner((settings, prompt, nativeMode) -> data -> {
			if (data.containsKey("result1"))
				return "完成";
			if (data.get("/target").contains("0"))
				return "空集合";
			assertThat(data.toString()).doesNotContain("business-key");
			return QUERY;
		});
		var summary = new ObjectSetSummaryDTO("saved", "type", "集合", "", "DYNAMIC", 1, null);
		var base = new ObjectQueryDTO("范围", List.of(), "", false, 1, 20);
		when(savedSets.detail(actor, "saved", 1)).thenReturn(new SavedObjectSetDTO(summary, base, List.of()));
		var variables = List
			.of(new AgentVariableDTO("target", "", "OBJECT_SET", "", true, "type", "saved", 1L, "orders", "orders"));
		var sets = new AgentDefinitionDTO("查询", "", "", "查询", "", 0.0, "p", 0L, "demo", List.of(), List.of(), variables,
				List.of(new AgentToolDTO("OBJECT", "orders", "", "type", 0L)));
		when(definitions.detail(actor, "a", 1)).thenReturn(new AgentDetailDTO(null, sets));
		var rows = java.util.stream.IntStream.range(0, 6)
			.mapToObj(index -> new ObjectInstanceDTO(UUID.randomUUID().toString(), "business-key", "订单", Map.of(), 1,
					"", 1, false, null))
			.toList();
		when(objects.query(eq(actor), eq("type"), any())).thenAnswer(invocation -> {
			ObjectQueryDTO query = invocation.getArgument(2);
			if (!query.expression().isEmpty()) {
				assertThat(query.search()).isEqualTo("范围");
				var included = query.expression().getFirst().ids();
				var allowed = rows.stream()
					.filter(row -> included.contains(row.id()) && !rows.getFirst().id().equals(row.id()))
					.toList();
				return new AccessPage<>(allowed, (long) allowed.size());
			}
			return new AccessPage<>(rows.stream().limit(query.pageSize()).toList(), 6L);
		});
		var answer = service.runAgent(actor, "a", input);
		assertThat(answer.objectSets().get("target"))
			.containsExactlyElementsOf(rows.stream().skip(1).map(ObjectInstanceDTO::id).toList());
		assertThat(answer.objectCitations()).hasSize(10).allSatisfy(citation -> {
			if ("orders".equals(citation.name()) && !rows.getFirst().id().equals(citation.id()))
				assertThat(citation.targets()).containsExactly("target");
			else
				assertThat(citation.targets()).isEmpty();
		});
		var empty = new AgentRunDTO(UUID.randomUUID().toString(), input.sessionId(), 1, null, "空集合", List.of(),
				Map.of(), true, false, Map.of(), false, Map.of("target", List.of()));
		assertThat(service.runAgent(actor, "a", empty).answer()).isEqualTo("空集合");
	}

	/**
	 * 前端伪造的集合变量名不能绕过定义。
	 */
	@Test
	void rejectsUnboundObjectSet() {
		var unbound = new AgentRunDTO(UUID.randomUUID().toString(), input.sessionId(), 1, null, "查询", List.of(),
				Map.of(), true, false, Map.of(), false, Map.of("unknown", List.of()));
		var service = runner((settings, prompt, nativeMode) -> data -> "未授权调用");
		assertThatThrownBy(() -> service.runAgent(actor, "a", unbound)).isInstanceOf(BusinessException.class);
	}

	/** 模型返回的引用文本不作为实际检索对象。 */
	@Test
	void ignoresModelSuppliedCitations() {
		var service = runner(
				(settings, prompt, nativeMode) -> data -> "检索结果 {\"objectCitations\":[{\"id\":\"fake\"}]}");
		assertThat(service.runAgent(actor, "a", input).objectCitations()).isEmpty();
	}

	/** 对象在模型生成期间变为不可见时，禁止交付旧答复、旧引用和增量内容。 */
	@Test
	void rejectsStaleObjectCitations() {
		var service = runner((settings, prompt, nativeMode) -> data -> {
			if (!data.containsKey("result1"))
				return QUERY;
			when(objects.query(eq(actor), eq("type"), any())).thenReturn(new AccessPage<>(List.of(), 0L));
			return "旧结果";
		});
		var output = new StringBuilder();
		assertThatThrownBy(() -> service.runAgent(actor, "a", input, output::append))
			.isInstanceOf(BusinessException.class)
			.hasMessage("对象检索结果已变化，请重新提问");
		assertThat(output).isEmpty();
		assertThat(failedSpans().getLast().kind()).isEqualTo("DELIVERY");
	}

	/** 查询权限不足时，没有第二次外发。 */
	@Test
	void blocksUnauthorizedObjects() {
		var calls = new AtomicInteger();
		var service = runner((settings, prompt, nativeMode) -> data -> {
			calls.incrementAndGet();
			return QUERY;
		});
		when(objects.query(eq(actor), eq("type"), any())).thenThrow(new BusinessException(403, "DENIED", "无权查询"));
		assertThatThrownBy(() -> service.runAgent(actor, "a", input)).isInstanceOf(BusinessException.class)
			.hasMessage("无权查询");
		assertThat(calls.get()).isOne();
		var spans = failedSpans();
		assertThat(spans.getLast().kind()).isEqualTo("OBJECT");
		assertThat(spans.getLast().errorCode()).isEqualTo("DENIED");
		assertThat(spans.getLast().status()).isEqualTo("FAILED");
	}

	/** 在两次外发之间撤销配置时，不允许将第一步结果带到下轮。 */
	@Test
	void revocationStopsFurtherCalls() {
		AtomicInteger calls = new AtomicInteger();
		var service = runner((settings, prompt, nativeMode) -> data -> {
			calls.incrementAndGet();
			when(definitions.detail(actor, "a", 1)).thenThrow(new BusinessException(404, "MISSING", "助手已删除"));
			return QUERY;
		});
		assertThatThrownBy(() -> service.runAgent(actor, "a", input)).isInstanceOf(BusinessException.class)
			.hasMessage("助手已删除");
		assertThat(calls.get()).isOne();
	}

	/** 模型反复提出同一调用时不再次执行。 */
	@Test
	void rejectsReplay() {
		var service = runner((settings, prompt, nativeMode) -> data -> QUERY);
		assertThatThrownBy(() -> service.runAgent(actor, "a", input)).isInstanceOf(BusinessException.class);
	}

	/** 多指令、重名和深层嵌套参数不能进入工具。 */
	@Test
	void rejectsAmbiguousReplies() {
		for (String reply : List.of(QUERY + QUERY, "{\"tool\":\"orders\",\"tool\":\"other\",\"arguments\":{}}",
				"{\"tool\":\"orders\",\"arguments\":{\"query\":{}}}",
				"{\"tool\":\"orders\",\"arguments\":{},\"answer\":\"额外内容\"}"))
			assertThatThrownBy(() -> AgentReply.parse(reply, true)).isInstanceOf(BusinessException.class);
	}

	/** 在本机提供受控的业务记录与模型响应。 */
	private AgentRunService runner(AgentModelGateway models) {
		when(definitions.detail(actor, "a", 1)).thenReturn(new AgentDetailDTO(null, definition));
		var row = new ObjectInstanceDTO("private-id", "business-key", "私密标题", Map.of("amount", "18", "address", "街道"),
				1, "", 1, false, null);
		when(objects.query(eq(actor), eq("type"), any())).thenReturn(new AccessPage<>(List.of(row), 7L));
		var tools = new AgentToolService(access, mock(LogicCatalogReader.class), mock(FunctionRegistry.class), objects,
				mock(LinkInstanceReader.class), savedSets, mock(ActionTypeReader.class));
		var scenarios = mock(io.ontoaxis.object.service.OntologySimulationService.class);
		when(scenarios.isolated(eq(actor), any()))
			.thenAnswer(invocation -> invocation.<java.util.function.Supplier<?>>getArgument(1).get());
		return new AgentRunService(access, definitions, this.storage, models, tools, mock(WikiService.class), scenarios,
				3, new ExecutionTracer(List.of()));
	}

}
