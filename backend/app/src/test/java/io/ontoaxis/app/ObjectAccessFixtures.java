package io.ontoaxis.app;

import io.ontoaxis.mcp.McpToolCatalog;

import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.ObjectSecurityConditionDTO;
import io.ontoaxis.object.dto.ObjectSecurityDTO;
import io.ontoaxis.object.dto.ObjectSecurityGroupDTO;
import io.ontoaxis.object.dto.ObjectSecurityMaskDTO;
import io.ontoaxis.object.dto.ObjectSecurityRuleDTO;
import io.ontoaxis.object.dto.OntologyEditDTO;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.object.service.impl.ObjectSecurityService;
import io.ontoaxis.object.service.impl.OntologyScenarioTransactionService;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 在已有动作、事件和关联的库中启用行权限，核验历史回放及图中每个端点的授权。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObjectAccessFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String LINK = "/api/object/link";

	private static final String GRAPH = "/api/object/graph/paths";

	private final AssertableApplicationContext context;

	private final AuthenticatedIdentity actor;

	private final ObjectSecurityService security;

	private ObjectAccessFixtures(AssertableApplicationContext context, AuthenticatedIdentity actor) {
		this.context = context;
		this.actor = actor;
		this.security = context.getBean(ObjectSecurityService.class);
	}

	/** 以已初始化的对象负责人身份创建订单、客户、所属区域及两段关联。 */
	static void verify(AssertableApplicationContext context, AuthenticatedIdentity actor) {
		new ObjectAccessFixtures(context, actor).verify();
	}

	/** 客户原本不在授权区域，更新后才可见。 */
	private void verify() {
		var db = context.getBean(DSLContext.class);
		String orders = ObjectLinkFixtures.type(context, "AccessOrder");
		String clients = ObjectLinkFixtures.type(context, "AccessClient");
		String regions = ObjectLinkFixtures.type(context, "AccessRegion");
		String order = ObjectLinkFixtures.instance(db, orders, "order-secret", "client-secret");
		String region = ObjectLinkFixtures.instance(db, regions, "region-secret", "");
		var actions = new ActionFixtures(context, subject -> {
			throw new AssertionError("不应切换测试身份");
		});
		String create = actions.define("AccessAdd", "CREATE", clients, "", "", "");
		String edit = actions.define("AccessChange", "EDIT", clients, "", "", "");
		String add = actions.request("", 0, Map.of("number", "client-secret"));
		String client = call(create + "/execute", add).at("/result/objectId").asString();
		String update = actions.request(client, 1, Map.of("client", "region-secret"));
		assertThat(call(edit + "/execute", update).at("/result/after/client").asString()).isEqualTo("region-secret");
		String first = link("AccessOrderClient", orders, clients);
		String second = link("AccessClientRegion", clients, regions);
		String edges = LINK + "/instances?typeId=" + first;
		assertThat(call(edges, null).at("/items/0/properties/ref").asString()).isEqualTo("client-secret");
		var path = new GraphQueryDTO(order, List.of(first, second), List.of(false, false), 1, 10);
		String query = JSON.writeValueAsString(path);
		assertThat(call(GRAPH, query).at("/paths/0/nodes/2/title").asString()).isEqualTo("region-secret");

		checkPublishedResources();
		assertThat(discover("list_action_types", Map.of("query", "AccessChange"), null).get("total").asInt()).isOne();
		restrict(clients, "client", "region-secret");
		assertThat(discover("list_action_types", Map.of("query", "AccessChange"), null).get("total").asInt()).isZero();
		checkEvents(clients, client);
		checkActions(clients, client, edit, update, actions.request(client, 2, Map.of("client", "replacement")));
		restrict(orders, "number", "order-secret");
		restrict(regions, "number", "region-secret");
		checkMcp(orders, clients, order, client, first);
		var edge = call(edges, null);
		assertThat(edge.at("/items/0/sourceTitle").asString()).isEqualTo(order);
		assertThat(edge.at("/items/0/targetTitle").asString()).isEqualTo(client);
		assertThat(edge.at("/items/0/properties").size()).isZero();
		assertThat(edge.toString()).doesNotContain("-secret");
		var graph = call(GRAPH, query);
		assertThat(graph.get("total").asInt()).isOne();
		assertThat(graph.at("/paths/0/nodes/0/title").asString()).isEqualTo(order);
		assertThat(graph.at("/paths/0/nodes/1/title").asString()).isEqualTo(client);
		assertThat(graph.at("/paths/0/nodes/2/title").asString()).isEqualTo(region);
		assertThat(graph.toString()).doesNotContain("-secret");
		var search = new GraphQueryDTO(order, path.linkTypeIds(), path.reverse(), 1, 10, "region-secret", "");
		assertThat(call(GRAPH, JSON.writeValueAsString(search)).get("total").asInt()).isZero();

		restrict(clients, "client", "other-region");
		assertThat(call(edges, null).get("total").asInt()).isZero();
		assertThat(call(LINK + "/instances?typeId=" + second, null).get("total").asInt()).isZero();
		assertThat(call(GRAPH, query).get("total").asInt()).isZero();
		var feed = context.getBean(ObjectEventFeed.class);
		assertThat(feed.positions(actor, clients, "ANY", 0, 10, false)).isEmpty();
		assertThatThrownBy(() -> feed.sampledFields(actor, clients, client, 2)).isInstanceOf(BusinessException.class);
		var scenario = context.getBean(OntologyScenarioTransactionService.class);
		assertThatThrownBy(() -> scenario.read(actor, List.of(), clients, client, 0))
			.isInstanceOf(BusinessException.class);
		restrict(orders, "number", "other-order");
		http(context, GRAPH, query, 404);
	}

	/** 自动化条件只允许明文字段，且不得取出旧版本中无权查看的行。 */
	private void checkEvents(String type, String id) {
		var feed = context.getBean(ObjectEventFeed.class);
		assertThat(feed.propertyTypes(actor, type)).containsOnlyKeys("number", "client");
		assertThat(feed.properties(actor, type)).containsExactly("number");
		assertThatThrownBy(() -> feed.sampledFields(actor, type, id, 1)).isInstanceOf(BusinessException.class);
		var fields = Map.of("number", "client-secret");
		assertThat(feed.sampledFields(actor, type, id, 2)).isEqualTo(fields);
		var positions = feed.positions(actor, type, "ANY", 0, 10, false);
		assertThat(positions).hasSize(1);
		var event = feed.change(actor, type, positions.getFirst().position());
		assertThat(event.version()).isEqualTo(2);
		assertThat(event.fields()).isEqualTo(fields);
		assertThat(event.previous()).isEmpty();
	}

	/**
	 * 旧规则缺省为只读，历史与重放均不能恢复旧值，模拟只读按策略脱敏。
	 * @param type 客户类型
	 * @param id 实例标识
	 * @param edit 编辑动作
	 * @param update 启用策略前完成的请求
	 * @param change 无权提交的请求
	 */
	private void checkActions(String type, String id, String edit, String update, String change) {
		String request = JSON.readTree(update).get("requestId").asString();
		var history = call("/api/object/action/runs/" + request, null);
		assertThat(history.toString()).doesNotContain("-secret");
		assertThat(call(edit + "/execute", update)).isEqualTo(history);
		http(context, edit + "/preview", change, 403);
		http(context, edit + "/execute", change, 403);
		var scenario = context.getBean(OntologyScenarioTransactionService.class);
		var action = new OntologyEditDTO(edit.substring(edit.lastIndexOf('/') + 1),
				JSON.readValue(change, ActionRequestDTO.class));
		assertThatThrownBy(() -> scenario.simulate(actor, List.of(action))).isInstanceOfSatisfying(
				BusinessException.class, failure -> assertThat(failure.code()).isEqualTo("OBJECT_WRITE_DENIED"));
		assertThat(scenario.read(actor, List.of(), type, id, 2).properties()).containsEntry("client", "******")
			.containsEntry("number", "client-secret");
	}

	/** 规则保留编码明文，所属编号只可脱敏展示。 */
	private void restrict(String type, String property, String expected) {
		var prior = security.detail(actor, type);
		var condition = new ObjectSecurityConditionDTO(property, "EQ", "CONSTANT", List.of(expected));
		var group = new ObjectSecurityGroupDTO("ALL", List.of(condition));
		var rule = new ObjectSecurityRuleDTO("指定范围", "USER", actor.subject(), actor.subject(), "ALL", List.of(group),
				List.of("number"), List.of("client"));
		var mask = new ObjectSecurityMaskDTO("client", "FULL", 0, 0, "*");
		security.save(actor, type,
				new ObjectSecurityDTO(prior.version(), prior.typeVersion(), true, List.of(rule), List.of(mask), null));
	}

	/** 预先同步含冗余外键属性的关联，用于验证端点的属性不会从关联中泄露。 */
	private String link(String code, String source, String target) {
		String body = """
				{"version":0,"definition":{"code":"%s","forwardName":"所属","reverseName":"下属","description":"",
				 "mode":"FOREIGN_KEY","cardinality":"MANY_TO_ONE","sourceTypeId":"%s","targetTypeId":"%s",
				 "sourceField":"client","targetField":"number","datasetId":"","revision":0,"attributes":{"ref":"client"}}}
				"""
			.formatted(code, source, target);
		String id = call(LINK + "/create", body).get("id").asString();
		String sync = """
				{"version":1,"runId":"%s","preview":false}
				""".formatted(UUID.randomUUID());
		assertThat(call(LINK + "/" + id + "/sync", sync).get("created").asInt()).isOne();
		return id;
	}

	/** 通过真实 MVC 入口验证序列化后的返回值。 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

	/**
	 * 查询与跨端读取都受对象权限约束，并且授权之外的关联不会参与计数。
	 * @param orders 订单类型
	 * @param clients 客户类型
	 * @param order 订单标识
	 * @param client 所属客户
	 * @param link 订单到客户的关联类型
	 */
	private void checkMcp(String orders, String clients, String order, String client, String link) {
		var allowed = Set.of("OBJECT:" + orders, "OBJECT:" + clients, "LINK:" + link);
		var queried = discover("get_object", Map.of("typeId", clients, "objectId", client), allowed);
		assertThat(queried.at("/properties/client").asString()).isEqualTo("******");
		var count = discover("aggregate_objects", Map.of("typeId", clients, "operator", "COUNT"), allowed);
		assertThat(count.at("/0/count").asLong()).isOne();
		assertThatThrownBy(() -> discover("aggregate_objects",
				Map.of("typeId", clients, "operator", "COUNT", "dimensions", List.of("client")), allowed))
			.isInstanceOf(BusinessException.class);
		assertThat(discover("list_link_types", Map.of("typeId", clients), allowed).get("total").asInt()).isOne();
		assertThat(discover("list_link_types", Map.of("typeId", clients), null).get("total").asInt()).isEqualTo(2);
		var partial = Set.of("LINK:" + link, "OBJECT:" + orders);
		assertThat(discover("list_link_types", Map.of("typeId", orders), partial).get("total").asInt()).isZero();
		assertThatThrownBy(() -> discover("get_linked_objects", Map.of("typeId", link, "objectId", order), partial))
			.isInstanceOf(BusinessException.class);
		var related = discover("get_linked_objects", Map.of("typeId", link, "objectId", order), allowed);
		assertThat(related.at("/items/0/object/id").asString()).isEqualTo(client);
		assertThat(related.at("/items/0/object/properties/client").asString()).isEqualTo("******");
		assertThat(related.toString()).doesNotContain("region-secret", "order-secret");
	}

	/**
	 * 函数与知识清单要求精确版本，未发布的草稿与知识正文不参与检索。
	 */
	private void checkPublishedResources() {
		String root = "/api/logic/function";
		String draft = """
				{"version":0,"definition":{"code":"AccessPrice","name":"分摊金额","description":"隐藏说明",
				 "inputs":[{"name":"parts","type":"NUMBER","description":"份数"}],
				 "blocks":[{"name":"price","operator":"DIVIDE","arguments":[{"kind":"NUMBER","value":"20"},{"kind":"REF","value":"parts"}]}],
				 "outputType":"NUMBER","tests":[{"name":"两份","inputs":{"parts":"2"},"expected":"10"}]}}
				""";
		String function = call(root + "/create", draft).at("/summary/id").asString();
		assertThat(discover("list_functions", Map.of("query", "AccessPrice"), null).get("total").asInt()).isZero();
		call(root + "/" + function + "/publish", "{\"version\":1}");
		String article = call("/api/wiki/article/create", """
				{"version":0,"definition":{"title":"订单编号","aliases":["单号"],"category":"TERM","topic":"订单",
				 "body":"仅正文命中","scope":"订单管理","source":"订单规范第一节","validFrom":"","validUntil":"",
				 "references":[]}}
				""").at("/summary/id").asString();
		String path = "/api/wiki/article/" + article;
		call(path + "/submit", "{\"version\":1,\"comment\":\"已核对来源\"}");
		call(path + "/publish", "{\"version\":2,\"comment\":\"已核对来源\"}");
		var allowed = Set.of("FUNCTION:" + function + ":1", "KNOWLEDGE:" + article + ":1");
		var wrong = Set.of("FUNCTION:" + function + ":2", "KNOWLEDGE:" + article + ":2");
		assertThat(discover("list_functions", Map.of("query", "AccessPrice"), allowed).get("total").asInt()).isOne();
		assertThat(discover("list_functions", Map.of("query", "AccessPrice"), wrong).get("total").asInt()).isZero();
		assertThat(discover("describe_function", Map.of("functionId", function, "version", 1), allowed).toString())
			.contains("parts", "NUMBER")
			.doesNotContain("隐藏说明", "DIVIDE", "两份");
		assertThat(discover("search_knowledge", Map.of("query", "订单编号"), allowed).at("/items/0/id").asString())
			.isEqualTo(article);
		assertThat(discover("search_knowledge", Map.of("query", "订单编号"), wrong).get("total").asInt()).isZero();
		assertThat(discover("search_knowledge", Map.of("query", "仅正文命中"), null).get("total").asInt()).isZero();
	}

	/**
	 * @param name 工具名称
	 * @param args 请求参数
	 * @param resources 模拟的资源范围，个人调用传 null
	 * @return 注册工具序列化前的业务返回内容
	 */
	private JsonNode discover(String name, Map<String, Object> args, Set<String> resources) {
		return JSON.valueToTree(context.getBean(McpToolCatalog.class).find(name).execute(actor, args, resources));
	}

}
