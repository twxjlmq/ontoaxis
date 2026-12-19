package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionTypeDTO;
import io.ontoaxis.object.dto.LinkDefinitionDTO;
import io.ontoaxis.object.dto.LinkTypeDTO;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.ActionTypeReader;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.LinkTypeReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.object.service.ObjectSetReader;
import io.ontoaxis.wiki.service.WikiService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 核对 MCP 资源限制、结构化参数和返回签名。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class McpDiscoveryServiceTest {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String ID = UUID.randomUUID().toString();

	private static final String OTHER = UUID.randomUUID().toString();

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "reader", "读取者");

	private final ObjectInstanceReader objects = mock(ObjectInstanceReader.class);

	private final ObjectSetReader sets = mock(ObjectSetReader.class);

	private final LinkTypeReader links = mock(LinkTypeReader.class);

	private final LinkInstanceReader edges = mock(LinkInstanceReader.class);

	private final LogicCatalogReader logic = mock(LogicCatalogReader.class);

	private final ActionTypeReader actions = mock(ActionTypeReader.class);

	private final ActionExecutionService execution = mock(ActionExecutionService.class);

	private final WikiService wiki = mock(WikiService.class);

	private final TestTools discovery = new TestTools(mock(McpToolService.class),
			new McpDiscoveryService(objects, sets, links, edges, logic, actions, execution, wiki));

	/**
	 * 模型提供的范围、错误发布序号和不完整授权不能进入领域调用。
	 */
	@Test
	void rejectsScopeEscalationAndBadInputs() {
		var machine = Set.of("OBJECT:" + OTHER, "FUNCTION:" + ID + ":2");
		reject("list_functions", Map.of("resources", List.of(ID)), null);
		reject("describe_function", Map.of("functionId", ID, "version", 3), machine);
		reject("list_action_types", Map.of(), machine);
		reject("describe_action_type", Map.of("actionId", ID, "version", 1), machine);
		reject("get_object", Map.of("typeId", ID, "objectId", OTHER), machine);
		reject("aggregate_objects", Map.of("typeId", ID, "operator", "COUNT"), Set.of());
		reject("aggregate_objects", Map.of("typeId", OTHER, "operator", "COUNT", "measure", "phone"), machine);
		reject("aggregate_objects", Map.of("typeId", ID, "operator", "SUM", "measure", "age"), null);
		reject("aggregate_objects", Map.of("typeId", ID, "operator", "COUNT", "dimensions", List.of("a", "b", "c")),
				null);
		reject("aggregate_objects", Map.of("typeId", ID, "operator", "MEDIAN"), null);
		reject("list_link_types", Map.of("typeId", OTHER, "page", 0), machine);
		reject("get_linked_objects", Map.of("typeId", ID, "objectId", OTHER), machine);
		reject("search_knowledge", Map.of("query", " "), null);
		reject("search_knowledge", Map.of("query", "a", "page", "1"), null);
		verifyNoInteractions(objects, sets, links, edges, logic, actions, execution, wiki);
	}

	/**
	 * 关联授权不意味着可以访问未列入清单的对端类型。
	 */
	@Test
	void checksBothEndpointsBeforeReadingInstances() {
		var definition = new LinkDefinitionDTO("Customer", "属于", "拥有", "", ID, OTHER, "FOREIGN_KEY", "MANY_TO_ONE",
				"owner", "id", "", 0, Map.of());
		when(links.detail(actor, ID, 0)).thenReturn(new LinkTypeDTO(ID, 1, "订单", "客户", definition, null));
		reject("get_linked_objects", Map.of("typeId", ID, "objectId", OTHER), Set.of("LINK:" + ID, "OBJECT:" + ID));
		reject("get_linked_objects", Map.of("typeId", ID, "objectId", OTHER), Set.of("LINK:" + ID, "OBJECT:" + OTHER));
		verifyNoInteractions(edges, objects);
	}

	/**
	 * 函数和知识各自向领域层传入独立的精确发布版本，缺少该类授权时在进入业务服务前拒绝。
	 */
	@Test
	void restrictsBeforePaging() {
		var allowed = Set.of("FUNCTION:" + ID + ":3", "OBJECT:" + OTHER);
		when(logic.publishedScalars(actor, "cost", Set.of(ID + ":3"), 2, 10))
			.thenReturn(new AccessPage<>(List.of(), 0));
		when(wiki.searchTitles(actor, "cost", Set.of(OTHER + ":4"), 1, 10)).thenReturn(new AccessPage<>(List.of(), 0));
		assertThat(discovery.call(actor, "list_functions", Map.of("query", "cost", "page", 2), allowed))
			.isEqualTo(new AccessPage<>(List.of(), 0));
		assertThatThrownBy(() -> discovery.call(actor, "search_knowledge", Map.of("query", "cost"), allowed))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(wiki);
		assertThat(
				discovery.call(actor, "search_knowledge", Map.of("query", "cost"), Set.of("KNOWLEDGE:" + OTHER + ":4")))
			.isEqualTo(new AccessPage<>(List.of(), 0));
	}

	/**
	 * 动作签名不返回条件、默认参数和审核人，函数签名不返回实现及输入说明。
	 */
	@Test
	void limitsSignaturesToCallableFields() {
		var action = new ActionDefinitionDTO("edit", "修改", "secret", "ACTIVE", OTHER, "EDIT", "", List.of("client"),
				List.of(), Map.of("client", "secret-default"), "client", "secret-condition", "secret-reviewer");
		when(actions.availableDetail(actor, ID, 3)).thenReturn(new ActionTypeDTO(ID, 3, "客户", action, null));
		when(execution.requireDefinition(actor, ID, 3)).thenReturn(action);
		assertThat(JSON.writeValueAsString(
				discovery.call(actor, "describe_action_type", Map.of("actionId", ID, "version", 3), null)))
			.contains("client", "requiresReview")
			.doesNotContain("secret");
		verify(actions).availableDetail(actor, ID, 3);
		verifyNoMoreInteractions(actions);
		var inputs = List.of(new LogicInputDTO("parts", "NUMBER", "secret-input"));
		var value = new LogicDefinitionDTO("Cost", "成本", "secret", inputs, List.of(), "NUMBER", List.of());
		when(logic.detail(actor, ID, 2)).thenReturn(new LogicDetailDTO(null, value));
		assertThat(JSON.writeValueAsString(discovery.call(actor, "describe_function",
				Map.of("functionId", ID, "version", 2), Set.of("FUNCTION:" + ID + ":2"))))
			.contains("parts", "NUMBER")
			.doesNotContain("secret", "blocks", "tests");
	}

	/**
	 * 分组聚合使用完整授权集合，不能对当前页做计算。
	 */
	@Test
	void aggregatesThroughObjectSetReader() {
		var query = new ObjectQueryDTO("青色", List.of(), "", false, 1, 10);
		var buckets = List.of(new ObjectBucketDTO(List.of("A"), "200", 55));
		when(sets.aggregate(actor, ID, query, List.of("category"), ObjectAggregateOperator.SUM, "cost"))
			.thenReturn(buckets);
		assertThat(discovery.call(actor, "aggregate_objects", Map.of("typeId", ID, "operator", "SUM", "measure", "cost",
				"dimensions", List.of("category"), "query", "青色"), Set.of("OBJECT:" + ID)))
			.isEqualTo(buckets);
		verifyNoInteractions(objects);
	}

	/**
	 * @param name 工具名
	 * @param arguments 被拒绝的调用参数
	 * @param resources 机器授权范围，个人调用传 null
	 */
	private void reject(String name, Map<String, Object> arguments, Set<String> resources) {
		assertThatThrownBy(() -> discovery.call(actor, name, arguments, resources))
			.isInstanceOf(BusinessException.class);
	}

}
