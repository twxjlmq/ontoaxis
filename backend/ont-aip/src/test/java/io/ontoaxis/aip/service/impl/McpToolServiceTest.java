package io.ontoaxis.aip.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.ontoaxis.aip.dto.McpActionPreviewDTO;
import io.ontoaxis.aip.dto.McpFunctionResultDTO;
import io.ontoaxis.aip.dto.McpKnowledgeDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.LinkInstanceDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectCatalogReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.service.WikiService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * MCP 不从参数采信主体、版本类型或审批凭证，输出不携带内部记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class McpToolServiceTest {

	private static final String ID = "494dc3d1-8323-4c68-9f0a-74cff5e38795";

	private static final String ENDPOINT = "693aa475-cb79-464d-ac43-529130cfaae1";

	private static final JsonMapper JSON = new JsonMapper();

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final ObjectCatalogReader types = mock(ObjectCatalogReader.class);

	private final ObjectInstanceReader objects = mock(ObjectInstanceReader.class);

	private final LinkInstanceReader links = mock(LinkInstanceReader.class);

	private final LogicCatalogReader catalog = mock(LogicCatalogReader.class);

	private final FunctionRegistry functions = mock(FunctionRegistry.class);

	private final ActionExecutionService actions = mock(ActionExecutionService.class);

	private final WikiService wiki = mock(WikiService.class);

	private final McpConfirmationService confirmations = mock(McpConfirmationService.class);

	private final TestTools tools = new TestTools(
			new McpToolService(types, objects, links, catalog, functions, actions, wiki, confirmations),
			mock(McpDiscoveryService.class));

	/** 冒充主体、透传查询和自行确认动作均不得进入领域服务。 */
	@Test
	void rejectsUndeclaredKeysAndOperations() {
		reject("list_object_types", Map.of("subject", "other"));
		reject("list_object_types", Map.of("page", 0));
		reject("describe_object_type", Map.of("typeId", ID, "includeHidden", true));
		reject("describe_object_type", Map.of());
		reject("query_objects", Map.of("typeId", ID, "subject", "other"));
		reject("query_objects", Map.of("typeId", ID, "filters", List.of()));
		reject("query_links", Map.of("typeId", ID, "objectId", ENDPOINT, "history", true));
		reject("preview_action", Map.of("actionId", ID, "version", 1, "values", Map.of(), "confirmed", true));
		reject("preview_action", Map.of("actionId", ID, "version", 1, "values", Map.of(), "requestId", ENDPOINT));
		reject("execute_action", Map.of("actionId", ID));
		reject("execute_action",
				Map.of("actionId", ID, "requestId", ENDPOINT, "version", 1, "values", Map.of(), "confirmed", true));
		verifyNoInteractions(confirmations);
		reject("read_knowledge", Map.of("id", ID, "release", 0));
		assertThatThrownBy(() -> tools.call(null, "query_objects", Map.of("typeId", ID)))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(types, objects, links, catalog, functions, actions, wiki);
	}

	/** 禁止非整数、越界页码、未绑定的端点版本、嵌套参数与超长数据。 */
	@Test
	void boundsInputBeforeLookup() {
		for (Object page : List.of(0, 100001, Long.MAX_VALUE, 1.5, 1.0, "1", false))
			reject("query_objects", Map.of("typeId", ID, "page", page));
		reject("query_objects", Map.of("typeId", "1-1-1-1-1"));
		reject("query_objects", Map.of("typeId", ID, "query", "a".repeat(129)));
		reject("query_links", Map.of("typeId", ID));
		reject("preview_action", Map.of("actionId", ID, "version", 1, "objectId", ENDPOINT, "values", Map.of()));
		reject("preview_action", Map.of("actionId", ID, "version", 1, "targetVersion", 1, "values", Map.of()));
		Map<String, String> tooMany = new HashMap<>();
		for (int i = 0; i < 33; i++)
			tooMany.put("key" + i, "value");
		for (Object invalid : List.of(tooMany, Map.of("key", Map.of()), Map.of("", "1"), Map.of("a".repeat(65), "x"),
				Map.of("key", "v".repeat(2001)), Map.of("key", "a\0b")))
			reject("run_function", Map.of("functionId", ID, "version", 1, "inputs", invalid));
		verifyNoInteractions(types, objects, links, catalog, functions, actions, wiki);
	}

	/** 对象和双向关系都受页大小约束，不序列化运行标识、审计人及无关属性。 */
	@Test
	void projectsOnlyAuthorizedObjectAndLinkData() {
		var audit = new RecordAuditDTO("private-id", "private-user", null);
		var object = new ObjectInstanceDTO(ENDPOINT, "private-key", "订单", Map.of("color", "青色"), 2, "private-run", 1,
				false, audit);
		when(objects.query(actor, ID, new ObjectQueryDTO("青色", List.of(), "", false, 1, 10)))
			.thenReturn(new AccessPage<>(List.of(object), 11));
		var page = tools.call(actor, "query_objects", Map.of("typeId", ID, "query", "青色"));
		assertThat(JSON.writeValueAsString(page)).contains("订单", "青色", "\"total\":11")
			.doesNotContain("private", "audit");
		var link = new LinkInstanceDTO("link", ID, ENDPOINT, "target", "from", "to", "订单", "顾客", "属于", "拥有", 3, 1,
				"private-run", Map.of("key", "private"), null, null, audit);
		when(links.instances(actor, ID, ENDPOINT, false, false, 2, 10)).thenReturn(new AccessPage<>(List.of(link), 13));
		var result = tools.call(actor, "query_links", Map.of("typeId", ID, "objectId", ENDPOINT, "page", 2L));
		assertThat(JSON.writeValueAsString(result)).contains("订单", "顾客", "属于", "拥有").doesNotContain("private", "audit");
	}

	/** 集合、列表和聚合均不能借用只读标量入口。 */
	@Test
	void requiresScalarSignaturesAndFixedRelease() {
		Map<String, String> inputs = Map.of("code", "123");
		Map<String, Object> request = Map.of("functionId", ID, "version", 4L, "inputs", inputs);
		for (String type : List.of("OBJECT_SET", "STRING_LIST", "NUMBER_LIST")) {
			when(catalog.detail(actor, ID, 4)).thenReturn(signature(type, "STRING"));
			reject("run_function", request);
		}
		when(catalog.detail(actor, ID, 4)).thenReturn(signature("STRING", "AGGREGATION_2D"));
		reject("run_function", request);
		verifyNoInteractions(functions);
		when(catalog.detail(actor, ID, 4)).thenReturn(signature("STRING", "BOOLEAN"));
		when(functions.execute(actor, ID, 4, inputs, LogicCaller.AIP))
			.thenReturn(new LogicResultDTO(null, "true", List.of(), List.of()));
		assertThat(tools.call(actor, "run_function", request)).isEqualTo(new McpFunctionResultDTO(ID, 4, "true"));
	}

	/** 变更预检只返回增删改属性名，不能写入或生成可提交的凭证。 */
	@Test
	void previewsWithoutExecutingOrReturningValues() {
		var preview = new ActionResultDTO(ENDPOINT, 5, "", Map.of("old", "private", "code", "before", "same", "x"),
				Map.of("new", "private", "code", "after", "same", "x"));
		when(actions.preview(eq(actor), eq(ID), any())).thenReturn(preview);
		var result = tools.call(actor, "preview_action", Map.of("actionId", ID, "version", 3, "objectId", ENDPOINT,
				"objectVersion", 4, "values", Map.of("code", "after")));
		assertThat(result).isEqualTo(new McpActionPreviewDTO(true, ENDPOINT, 5, "", List.of("code", "new", "old")));
		var captured = ArgumentCaptor.forClass(ActionRequestDTO.class);
		verify(actions).preview(eq(actor), eq(ID), captured.capture());
		var request = captured.getValue();
		assertThat(UUID.fromString(request.requestId()).toString()).isEqualTo(request.requestId());
		assertThat(request).isEqualTo(
				new ActionRequestDTO(request.requestId(), 3, ENDPOINT, 4, "", 0, "", 0, Map.of("code", "after")));
		verifyNoMoreInteractions(actions);
	}

	/** 只按固定发布版本取正式引用，截断时不切开 Unicode 码点。 */
	@Test
	void readsOnlyCurrentCitationsAndLimitsText() {
		String excerpt = "内容".repeat(1999) + "📦包";
		var article = new WikiDefinitionDTO("标题", "目录", "RULE",
				"【PDF 原件 00000000-0000-0000-0000-000000000001】\n" + excerpt + "尾部", List.of(), "内部条件", "来源", "", "",
				List.of());
		when(wiki.citation(actor, ID, 2)).thenReturn(new WikiDetailDTO(null, article));
		assertThat(tools.call(actor, "read_knowledge", Map.of("id", ID, "release", 2)))
			.isEqualTo(new McpKnowledgeDTO(ID, 2, "标题", excerpt, true));
		verify(wiki).citation(actor, ID, 2);
		verifyNoMoreInteractions(wiki);
	}

	private LogicDetailDTO signature(String input, String output) {
		return new LogicDetailDTO(null, new LogicDefinitionDTO("test", "名称", "说明",
				List.of(new LogicInputDTO("code", input, "")), List.of(), output, List.of()));
	}

	private void reject(String name, Map<String, Object> arguments) {
		assertThatThrownBy(() -> tools.call(actor, name, arguments)).isInstanceOf(BusinessException.class);
	}

}
