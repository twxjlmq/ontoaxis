package io.ontoaxis.app;

import io.ontoaxis.mcp.McpToolCatalog;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.automation.service.AutomationService;
import io.ontoaxis.automation.service.impl.AutomationQueueService;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectSecurityConditionDTO;
import io.ontoaxis.object.dto.ObjectSecurityGroupDTO;
import io.ontoaxis.object.dto.ObjectSecurityRuleDTO;
import io.ontoaxis.object.service.impl.ObjectSecurityService;
import org.jooq.DSLContext;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 使用真实动作、审批、自动化和个人令牌，验证对象写入授权在各个执行阶段都有效。 拒绝后同时检查实例、关联或事件，确保没有部分写入。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObjectWriteFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String ACTION = "/api/object/action";

	private static final String ASSIGNEE = "second";

	private static final List<String> FIELDS = List.of("number", "client");

	private static final List<String> CLIENT = List.of("client");

	private static final List<String> LINKS = List.of("LINK", "UNLINK");

	private final AssertableApplicationContext context;

	private final AuthenticatedIdentity actor;

	private final Consumer<String> login;

	private final ActionFixtures actions;

	private final DSLContext db;

	/**
	 * @param context 真实事务与隔离测试库
	 * @param actor 类型负责人
	 * @param login 切换登录主体
	 */
	private ObjectWriteFixtures(AssertableApplicationContext context, AuthenticatedIdentity actor,
			Consumer<String> login) {
		this.context = context;
		this.actor = actor;
		this.login = login;
		this.actions = new ActionFixtures(context, login);
		this.db = context.getBean(DSLContext.class);
	}

	/**
	 * @param context 真实事务与隔离测试库
	 * @param actor 类型负责人
	 * @param login 切换登录主体
	 */
	static void verify(AssertableApplicationContext context, AuthenticatedIdentity actor, Consumer<String> login) {
		var fixtures = new ObjectWriteFixtures(context, actor, login);
		fixtures.verifyActions();
		fixtures.verifyDelegation();
		fixtures.verifyLinks();
		fixtures.verifyApproval();
		fixtures.verifyPersonalToken();
		fixtures.verifyAutomation();
	}

	/**
	 * 有动作权限也不能写入未授权属性。参数省略时产生的固定值和默认值同样需要属性授权。
	 */
	private void verifyActions() {
		String type = ObjectLinkFixtures.type(context, "WriteOrder");
		String fixed = withClient(type, "WriteFixed", false);
		String defaulted = withClient(type, "WriteDefault", true);
		String edit = actions.define("WriteEdit", "EDIT", type, "", "", "");
		String remove = actions.define("WriteDelete", "DELETE", type, "", "", "");
		grant(type, List.of("CREATE"), CLIENT);
		deny(defaulted, actions.request("", 0, Map.of("number", "no-key")));
		grant(type, List.of("CREATE"), List.of("number"));
		deny(defaulted, actions.request("", 0, Map.of("number", "no-default")));
		assertThat(active(type)).isZero();

		save(type, rule(actor.subject(), List.of("CREATE", "EDIT"), FIELDS, List.of("east")));
		deny(defaulted, actions.request("", 0, Map.of("number", "wrong-area", "client", "west")));
		String request = actions.request("", 0, Map.of("number", "allowed"));
		var created = execute(defaulted, request);
		String id = created.at("/result/objectId").asString();
		assertThat(created.at("/result/objectVersion").asLong()).isOne();
		assertThat(active(type)).isOne();
		assertThat(client(id)).isEqualTo("east");
		deny(edit, actions.request(id, 1, Map.of("client", "west")));
		deny(remove, actions.request(id, 1, Map.of()));

		// 前后分别符合两条不同规则时，不能拼接为跨区域写入权限。
		save(type, rule(actor.subject(), List.of("EDIT"), CLIENT, List.of("east")),
				rule(actor.subject(), List.of("EDIT"), CLIENT, List.of("west")));
		deny(edit, actions.request(id, 1, Map.of("client", "west")));
		grant(type, List.of("EDIT"), List.of());
		deny(edit, actions.request(id, 1, Map.of("client", "north")));
		deny(fixed, actions.request(id, 1, Map.of()));
		assertThat(client(id)).isEqualTo("east");
		assertThat(events(id)).isOne();

		save(type, rule(actor.subject(), List.of("EDIT", "DELETE"), CLIENT, List.of("east", "north")));
		String change = actions.request(id, 1, Map.of("client", "north"));
		var preview = call(edit + "/preview", change);
		assertThat(preview.at("/before/client").asString()).isEqualTo("east");
		assertThat(preview.at("/after/client").asString()).isEqualTo("north");
		assertThat(client(id)).isEqualTo("east");
		var updated = execute(edit, change);
		assertThat(updated.at("/result/objectVersion").asLong()).isEqualTo(2);
		assertThat(client(id)).isEqualTo("north");
		String history = ACTION + "/runs/" + updated.get("id").asString();
		var prior = call(history, null);
		assertThat(prior.at("/result/objectId").asString()).isEqualTo(id);
		assertThat(prior.at("/result/objectVersion").asLong()).isEqualTo(2);
		assertThat(prior.toString()).doesNotContain("east", "north");
		assertThat(execute(edit, change)).isEqualTo(prior);
		assertThat(events(id)).isEqualTo(2);
		execute(remove, actions.request(id, 2, Map.of()));
		assertThat(active(type)).isZero();
		assertThat(events(id)).isEqualTo(3);
	}

	/**
	 * @param type 对象类型
	 * @param code 动作编码
	 * @param expose 是否允许用户覆盖预设客户
	 * @return 动作访问路径
	 */
	private String withClient(String type, String code, boolean expose) {
		String body = """
				{"version":0,"definition":{"code":"%s","name":"%s","description":"","status":"ACTIVE","typeId":"%s",
				 "effect":"%s","linkTypeId":"","parameters":%s,"required":[],"defaults":{"client":"east"},
				 "conditionField":"","conditionValue":"","reviewer":""}}
				""".formatted(code, code, type, expose ? "CREATE" : "EDIT",
				JSON.writeValueAsString(expose ? FIELDS : List.of()));
		return ACTION + "/" + call(ACTION + "/create", body).get("id").asString();
	}

	/**
	 * 来源类型需获准改写外键，目标类型需分别授权建立和解除。失败时保持关联和外键一致。
	 */
	private void verifyLinks() {
		String orders = ObjectLinkFixtures.type(context, "WriteLinkOrder");
		String clients = ObjectLinkFixtures.type(context, "WriteLinkClient");
		String source = ObjectLinkFixtures.instance(db, orders, "order", "");
		String target = ObjectLinkFixtures.instance(db, clients, "customer", "");
		String relation = call("/api/object/link/create",
				"""
						{"version":0,"definition":{"code":"WriteOrderClient","forwardName":"归属","reverseName":"订单","description":"",
						 "mode":"FOREIGN_KEY","cardinality":"MANY_TO_ONE","sourceTypeId":"%s","targetTypeId":"%s",
						 "sourceField":"client","targetField":"number","datasetId":"","revision":0,"attributes":{}}}
						"""
					.formatted(orders, clients))
			.get("id")
			.asString();
		String add = actions.define("WriteLink", "LINK", orders, relation, "", "");
		String remove = actions.define("WriteUnlink", "UNLINK", orders, relation, "", "");
		String edit = actions.define("WriteDirectKey", "EDIT", orders, "", "", "");
		String create = actions.define("WriteAutomationOrder", "CREATE", orders, "", "", "");
		String edges = "/api/object/link/instances?typeId=" + relation;
		// 即使没有现存关联，任意一端受保护也不能经普通编辑设置已发布的外键。
		grant(orders, List.of("EDIT"), CLIENT);
		deny(edit, actions.request(source, 1, Map.of("client", "customer")));
		configure(orders, false);
		grant(clients, LINKS, List.of());
		deny(edit, actions.request(source, 1, Map.of("client", "customer")));
		assertThat(events(source)).isZero();
		assertThat(client(source)).isEmpty();

		grant(orders, LINKS, CLIENT);
		grant(clients, List.of(), List.of());
		deny(add, actions.linkRequest(source, 1, target, ""));
		grant(clients, List.of("LINK"), List.of());
		grant(orders, LINKS, List.of());
		deny(add, actions.linkRequest(source, 1, target, ""));
		assertThat(call(edges, null).get("total").asInt()).isZero();
		assertThat(client(source)).isEmpty();
		grant(orders, LINKS, CLIENT);
		var linked = execute(add, actions.linkRequest(source, 1, target, ""));
		String edge = linked.at("/result/linkId").asString();
		assertThat(edge).isNotBlank();
		assertThat(client(source)).isEqualTo("customer");
		deny(remove, actions.linkRequest(source, 2, target, edge));
		assertThat(call(edges, null).get("total").asInt()).isOne();
		assertThat(client(source)).isEqualTo("customer");
		grant(clients, LINKS, List.of());
		execute(remove, actions.linkRequest(source, 2, target, edge));
		assertThat(call(edges, null).get("total").asInt()).isZero();
		assertThat(client(source)).isNullOrEmpty();

		var again = execute(add, actions.linkRequest(source, 3, target, ""));
		verifyDelegatedUnlink(orders, clients, source, target, remove, again.at("/result/linkId").asString(), edges);
		grant(orders, List.of("CREATE", "LINK", "UNLINK"), FIELDS);
		grant(clients, LINKS, List.of());
		verifyAutomaticLinks(orders, target, create, add, remove, edges);
	}

	/**
	 * 非负责人只在两端均获得读取权限后看到关联，且只能经授权动作解除。
	 * @param orders 订单类型
	 * @param clients 客户类型
	 * @param source 订单标识
	 * @param target 客户标识
	 * @param remove 解除关联动作
	 * @param edge 现存关联标识
	 * @param edges 关联实例查询路径
	 */
	private void verifyDelegatedUnlink(String orders, String clients, String source, String target, String remove,
			String edge, String edges) {
		save(orders, rule(ASSIGNEE, List.of("UNLINK"), CLIENT, List.of()));
		login.accept(ASSIGNEE);
		try {
			assertThat(call(edges, null).get("total").asInt()).isZero();
		}
		finally {
			login.accept(actor.subject());
		}
		save(clients, rule(ASSIGNEE, List.of("UNLINK"), List.of(), List.of()));
		login.accept(ASSIGNEE);
		try {
			var visible = call(edges, null);
			assertThat(visible.get("total").asInt()).isOne();
			assertThat(visible.at("/items/0/id").asString()).isEqualTo(edge);
			assertThat(visible.at("/items/0/sourceTitle").asString()).isEqualTo(source);
			assertThat(visible.at("/items/0/targetTitle").asString()).isEqualTo(target);
			assertThat(visible.at("/items/0/properties").size()).isZero();
			assertThat(call(remove + "/available?release=0", null).toString()).contains("WriteUnlink");
			execute(remove, actions.linkRequest(source, 4, target, edge));
			assertThat(call(edges, null).get("total").asInt()).isZero();
			assertThat(client(source)).isNullOrEmpty();
			assertThat(events(source)).isEqualTo(4);
		}
		finally {
			login.accept(actor.subject());
		}
	}

	/**
	 * 创建事件按参数建立关联，再使用集合逐对象步骤绑定实际生成的关联标识和版本进行解除。
	 * @param orders 订单类型
	 * @param target 目标客户
	 * @param create 创建订单动作
	 * @param add 建立关联动作
	 * @param remove 解除关联动作
	 * @param edges 关联实例查询路径
	 */
	private void verifyAutomaticLinks(String orders, String target, String create, String add, String remove,
			String edges) {
		String linkRule = """
				{"version":0,"definition":{"name":"订单关联客户","description":"","triggerType":"OBJECT","sourceId":"%s",
				 "eventKind":"CREATE","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				 "functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,"actionId":"%s","actionVersion":1,
				 "parameters":{"$targetId":"%s","$targetVersion":"1"},"notification":""}}
				""".formatted(orders, add.substring(add.lastIndexOf('/') + 1), target);
		String root = "/api/automation/rule";
		String addPath = root + "/" + call(root + "/create", linkRule).at("/summary/id").asString();
		call(addPath + "/publish", "{\"version\":1}");
		String source = execute(create, actions.request("", 0, Map.of("number", "auto-linked"))).at("/result/objectId")
			.asString();
		var automation = context.getBean(AutomationService.class);
		automation.dispatch();
		var added = call(addPath + "/runs", null).at("/items/0");
		assertThat(added.get("status").asString()).as(added.toString()).isEqualTo("SUCCEEDED");
		assertThat(added.get("eventId").asString()).isEqualTo(source);
		var current = call(edges, null);
		assertThat(current.get("total").asInt()).isOne();
		var edge = current.at("/items/0");
		assertThat(edge.get("sourceId").asString()).isEqualTo(source);
		assertThat(edge.get("targetId").asString()).isEqualTo(target);
		assertThat(client(source)).isEqualTo("customer");
		assertThat(events(source)).isEqualTo(2);
		call(addPath + "/disable", "{\"version\":2}");

		String unlinkRule = """
				{"version":0,"definition":{"name":"解除指定订单关联","description":"","triggerType":"OBJECT_SET",
				 "sourceId":"%s","eventKind":"OBJECT_SET","matchMode":"EVERY","field":"number","operator":"EQ",
				 "expected":"auto-linked","functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,
				 "actionId":"","actionVersion":0,"parameters":{},"notification":"",
				 "schedule":{"frequency":"INTERVAL","minutes":1,"time":"09:00","weekday":1,"zone":"Asia/Shanghai",
				 "missed":"LATEST","thresholdOperator":"GTE","threshold":0,"memberMode":"EACH"},
				 "steps":[{"key":"detach","name":"解除关联","kind":"ACTION","refId":"%s","version":1,
				 "bindings":{"$targetId":"%s","$targetVersion":"1","$linkId":"%s","$linkVersion":"%s"},
				 "requireTrue":false,"text":"","reviewers":[],"condition":"","expected":""}]}}
				""".formatted(orders, remove.substring(remove.lastIndexOf('/') + 1), target, edge.get("id").asString(),
				edge.get("version").asLong());
		String ruleId = call(root + "/create", unlinkRule).at("/summary/id").asString();
		String removePath = root + "/" + ruleId;
		call(removePath + "/publish", "{\"version\":1}");
		db.execute("""
				update ont_automation_rule set cursor_no=floor(extract(epoch from now())/60)-8,next_poll_at=now()
				where id=?
				""", UUID.fromString(ruleId));
		automation.dispatch();
		var removed = call(removePath + "/runs", null).at("/items/0");
		assertThat(removed.get("status").asString()).as(removed.toString()).isEqualTo("SUCCEEDED");
		assertThat(removed.get("eventId").asString()).isEqualTo(source);
		assertThat(removed.at("/steps/0/status").asString()).isEqualTo("SUCCEEDED");
		assertThat(client(source)).isNullOrEmpty();
		assertThat(events(source)).isEqualTo(3);
		assertThat(call(edges, null).get("total").asInt()).isZero();
		call(removePath + "/disable", "{\"version\":2}");
	}

	/**
	 * 非负责人只获得指定发布动作的执行权限，不得读取建模定义或借用他人的写入范围。
	 */
	private void verifyDelegation() {
		String type = ObjectLinkFixtures.type(context, "DelegatedOrder");
		String edit = actions.define("DelegatedEdit", "EDIT", type, "", "", "");
		String order = ObjectLinkFixtures.instance(db, type, "delegated", "old");
		context.getBean(IdentityDirectoryService.class)
			.syncVerifiedIdentity(new AuthenticatedIdentity(actor.issuer(), ASSIGNEE, ASSIGNEE));
		var role = context.getBean(RoleManagementService.class)
			.createRole("order_operator", "订单经办人", true, BusinessWriteFixtures.metadata());
		context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(), List.of("object:type:read", "object:instance:read", "object:link:read",
					"object:action:read", "object:action:execute"), BusinessWriteFixtures.metadata());
		context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(ASSIGNEE), BusinessWriteFixtures.metadata());
		save(type, rule(ASSIGNEE, List.of("EDIT"), CLIENT, List.of("old", "new")));
		login.accept(ASSIGNEE);
		try {
			assertThat(call(ACTION + "/available", null).toString()).contains("DelegatedEdit");
			assertThat(call(edit + "/available?release=0", null).toString()).contains("DelegatedEdit");
			http(context, edit + "/detail?release=0", null, 404);
			deny(edit, actions.request(order, 1, Map.of("client", "outside")));
			execute(edit, actions.request(order, 1, Map.of("client", "new")));
			assertThat(client(order)).isEqualTo("new");
			assertThat(db.fetchSingle("select updater_id from ont_object_instance where id=?", UUID.fromString(order))
				.get(0, String.class)).isEqualTo(ASSIGNEE);
		}
		finally {
			login.accept(actor.subject());
		}
	}

	/**
	 * 审批通过后仍以原申请人的当前授权执行。撤权不能提前消费版本，重新申请可正常执行。
	 */
	private void verifyApproval() {
		actions.prepareReviewer(actor);
		String type = ObjectLinkFixtures.type(context, "ReviewedWriteOrder");
		String edit = actions.define("ReviewedWriteEdit", "EDIT", type, "", "selected", "");
		String order = ObjectLinkFixtures.instance(db, type, "review", "initial");
		grant(type, List.of("EDIT"), CLIENT);
		String refused = pending(edit, order, "stale");
		grant(type, List.of(), List.of());
		approve(refused);
		assertThat(call(ACTION + "/runs/" + refused, null).get("status").asString()).isEqualTo("FAILED");
		assertThat(client(order)).isEqualTo("initial");
		assertThat(events(order)).isZero();
		grant(type, List.of("EDIT"), CLIENT);
		String permitted = pending(edit, order, "approved");
		approve(permitted);
		assertThat(call(ACTION + "/runs/" + permitted, null).get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(client(order)).isEqualTo("approved");
		assertThat(events(order)).isOne();
	}

	/**
	 * @param edit 待审批的动作
	 * @param order 订单标识
	 * @param value 修改目标
	 * @return 审批请求标识
	 */
	private String pending(String edit, String order, String value) {
		var run = call(edit + "/execute", actions.request(order, 1, Map.of("client", value)));
		assertThat(run.get("status").asString()).isEqualTo("PENDING");
		return run.get("id").asString();
	}

	/**
	 * @param request 原申请人的请求标识
	 */
	private void approve(String request) {
		login.accept("selected");
		try {
			http(context, "/api/automation/action-review/" + request + "/decide",
					"{\"approve\":true,\"comment\":\"同意\"}", 200);
		}
		finally {
			login.accept(actor.subject());
		}
	}

	/**
	 * 个人令牌只能提出申请。申请与本人确认均需有效的创建和主键写入权限。
	 */
	private void verifyPersonalToken() {
		String type = ObjectLinkFixtures.type(context, "McpWriteOrder");
		String create = actions.define("McpWriteCreate", "CREATE", type, "", "", "");
		String action = create.substring(create.lastIndexOf('/') + 1);
		var token = McpConfirmationFixtures.token(context,
				context.getBean(McpToolCatalog.class).required("execute_action"));
		String root = "/api/aip/mcp/confirmations/";
		grant(type, List.of("CREATE"), List.of("number"));
		var stale = McpConfirmationFixtures.request(context, token, action, UUID.randomUUID().toString(), "stale");
		assertThat(stale.status()).isEqualTo("WAITING_CONFIRMATION");
		grant(type, List.of(), List.of());
		assertThatThrownBy(() -> McpConfirmationFixtures.request(context, token, action, UUID.randomUUID().toString(),
				"forbidden"))
			.isInstanceOf(BusinessException.class);
		http(context, root + stale.id() + "/confirm", "{}", 403);
		assertThat(active(type)).isZero();
		http(context, root + stale.id() + "/reject", "{}", 200);
		grant(type, List.of("CREATE"), List.of("number"));
		var approved = McpConfirmationFixtures.request(context, token, action, UUID.randomUUID().toString(),
				"approved");
		assertThat(active(type)).isZero();
		assertThat(call(root + approved.id() + "/confirm", "{}").get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(active(type)).isOne();
		String object = db.fetchSingle("select id from ont_object_instance where type_id=?", UUID.fromString(type))
			.get(0, String.class);
		String edit = actions.define("McpWriteEdit", "EDIT", type, "", "", "");
		String delete = actions.define("McpWriteDelete", "DELETE", type, "", "", "");
		grant(type, List.of("EDIT", "DELETE"), CLIENT);
		var change = McpConfirmationFixtures.request(context, token,
				Map.of("actionId", edit.substring(edit.lastIndexOf('/') + 1), "requestId", UUID.randomUUID().toString(),
						"version", 1, "objectId", object, "objectVersion", 1, "values", Map.of("client", "east")));
		assertThat(client(object)).isNullOrEmpty();
		assertThat(call(root + change.id() + "/confirm", "{}").get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(client(object)).isEqualTo("east");
		var removal = McpConfirmationFixtures.request(context, token,
				Map.of("actionId", delete.substring(delete.lastIndexOf('/') + 1), "requestId",
						UUID.randomUUID().toString(), "version", 1, "objectId", object, "objectVersion", 2, "values",
						Map.of()));
		assertThat(active(type)).isOne();
		assertThat(call(root + removal.id() + "/confirm", "{}").get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(active(type)).isZero();
		assertThat(events(object)).isEqualTo(3);
		verifyPersonalLink(token, root);
	}

	/** 同一请求在申请与确认之间若失去目标权限，关联和外键都须保持原状。 */
	private void verifyPersonalLink(io.ontoaxis.access.security.ExternalAuthentication token, String root) {
		String orders = ObjectLinkFixtures.type(context, "McpLinkOrder");
		String clients = ObjectLinkFixtures.type(context, "McpLinkClient");
		String source = ObjectLinkFixtures.instance(db, orders, "order", "");
		String target = ObjectLinkFixtures.instance(db, clients, "customer", "");
		String relation = call("/api/object/link/create",
				"""
						{"version":0,"definition":{"code":"McpOrderClient","forwardName":"归属","reverseName":"订单","description":"",
						 "mode":"FOREIGN_KEY","cardinality":"MANY_TO_ONE","sourceTypeId":"%s","targetTypeId":"%s",
						 "sourceField":"client","targetField":"number","datasetId":"","revision":0,"attributes":{}}}
						"""
					.formatted(orders, clients))
			.get("id")
			.asString();
		String add = actions.define("McpLink", "LINK", orders, relation, "", "");
		String remove = actions.define("McpUnlink", "UNLINK", orders, relation, "", "");
		grant(orders, LINKS, CLIENT);
		grant(clients, LINKS, List.of());
		var args = new java.util.HashMap<String, Object>(Map.of("actionId", add.substring(add.lastIndexOf('/') + 1),
				"requestId", UUID.randomUUID().toString(), "version", 1, "objectId", source, "objectVersion", 1,
				"targetId", target, "targetVersion", 1, "values", Map.of()));
		var denied = McpConfirmationFixtures.request(context, token, args);
		grant(clients, List.of(), List.of());
		http(context, root + denied.id() + "/confirm", "{}", 403);
		assertThat(events(source)).isZero();
		assertThat(client(source)).isEmpty();
		http(context, root + denied.id() + "/reject", "{}", 200);
		grant(clients, LINKS, List.of());
		args.put("requestId", UUID.randomUUID().toString());
		var create = McpConfirmationFixtures.request(context, token, args);
		assertThat(call(root + create.id() + "/confirm", "{}").get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(client(source)).isEqualTo("customer");
		String edges = "/api/object/link/instances?typeId=" + relation;
		var edge = call(edges, null).at("/items/0");
		args.put("actionId", remove.substring(remove.lastIndexOf('/') + 1));
		args.put("requestId", UUID.randomUUID().toString());
		args.put("objectVersion", 2);
		args.put("linkId", edge.get("id").asString());
		args.put("linkVersion", edge.get("version").asLong());
		var end = McpConfirmationFixtures.request(context, token, args);
		assertThat(call(root + end.id() + "/confirm", "{}").get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(client(source)).isNullOrEmpty();
		assertThat(call(edges, null).get("total").asInt()).isZero();
		assertThat(events(source)).isEqualTo(2);
	}

	/**
	 * 订阅发布与入队均不固化执行权限，撤销编辑后队列中的任务不能继续写入。
	 */
	private void verifyAutomation() {
		String type = ObjectLinkFixtures.type(context, "AutoWriteOrder");
		String create = actions.define("AutoWriteCreate", "CREATE", type, "", "", "");
		String edit = actions.define("AutoWriteEdit", "EDIT", type, "", "", "");
		grant(type, List.of("CREATE", "EDIT"), FIELDS);
		String rule = """
				{"version":0,"definition":{"name":"更新受限订单","description":"","triggerType":"OBJECT","sourceId":"%s",
				 "eventKind":"CREATE","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				 "functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,"actionId":"%s","actionVersion":1,
				 "parameters":{"client":"processed"},"notification":""}}
				""".formatted(type, edit.substring(edit.lastIndexOf('/') + 1));
		String root = "/api/automation/rule";
		String path = root + "/" + call(root + "/create", rule).at("/summary/id").asString();
		call(path + "/publish", "{\"version\":1}");
		String first = execute(create, actions.request("", 0, Map.of("number", "first"))).at("/result/objectId")
			.asString();
		var automation = context.getBean(AutomationService.class);
		automation.dispatch();
		assertThat(client(first)).isEqualTo("processed");
		String second = execute(create, actions.request("", 0, Map.of("number", "second"))).at("/result/objectId")
			.asString();
		db.execute("update ont_automation_rule set next_poll_at=now() where id=?",
				UUID.fromString(path.substring(path.lastIndexOf('/') + 1)));
		assertThat(context.getBean(AutomationQueueService.class).collect(10)).isOne();
		grant(type, List.of("CREATE"), List.of("number"));
		automation.dispatch();
		assertThat(client(second)).isNullOrEmpty();
		assertThat(events(second)).isOne();
		var runs = call(path + "/runs", null);
		assertThat(runs.get("total").asInt()).isEqualTo(2);
		var blocked = runs.get("items").get(0);
		assertThat(blocked.get("eventId").asString()).isEqualTo(second);
		assertThat(blocked.get("status").asString()).isIn("RETRY", "DEAD");
	}

	/**
	 * @param type 类型标识
	 * @param operations 负责人可执行操作
	 * @param editable 同一规则允许写入的明文属性
	 */
	private void grant(String type, List<String> operations, List<String> editable) {
		save(type, rule(actor.subject(), operations, editable, List.of()));
	}

	/**
	 * @param subject 当前用户
	 * @param operations 写操作
	 * @param editable 可写属性
	 * @param clients 允许访问的客户，空列表表示任意客户
	 * @return 限定访问范围的同主体规则
	 */
	private ObjectSecurityRuleDTO rule(String subject, List<String> operations, List<String> editable,
			List<String> clients) {
		var condition = new ObjectSecurityConditionDTO("client", "IN", "CONSTANT", clients);
		List<ObjectSecurityGroupDTO> groups = clients.isEmpty() ? List.of()
				: List.of(new ObjectSecurityGroupDTO("ALL", List.of(condition)));
		return new ObjectSecurityRuleDTO("订单权限" + String.join("-", clients), "USER", subject, subject, "ALL", groups,
				FIELDS, List.of(), operations, editable);
	}

	/**
	 * @param type 类型标识
	 * @param rules 完整替换的安全策略
	 */
	private void save(String type, ObjectSecurityRuleDTO... rules) {
		configure(type, true, rules);
	}

	/**
	 * @param type 类型标识
	 * @param enabled 是否启用权限
	 * @param rules 完整替换的安全策略
	 */
	private void configure(String type, boolean enabled, ObjectSecurityRuleDTO... rules) {
		var prior = context.getBean(ObjectSecurityService.class).detail(actor, type);
		String request = JSON.writeValueAsString(Map.of("version", prior.version(), "typeVersion", prior.typeVersion(),
				"enabled", enabled, "masks", List.of(), "rules", rules));
		call("/api/object/security/" + type + "/save", request);
	}

	/**
	 * @param action 动作路径
	 * @param request 预检与正式执行共用的请求
	 */
	private void deny(String action, String request) {
		http(context, action + "/preview", request, 403);
		http(context, action + "/execute", request, 403);
	}

	/**
	 * @param action 动作路径
	 * @param request 需要立即执行的请求
	 * @return 成功写入的动作记录
	 */
	private JsonNode execute(String action, String request) {
		var run = call(action + "/execute", request);
		assertThat(run.get("status").asString()).isEqualTo("SUCCEEDED");
		return run;
	}

	/**
	 * @param path 业务地址
	 * @param body 请求正文，GET 请求传 null
	 * @return 成功响应的数据部分
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

	/**
	 * @param type 类型标识
	 * @return 未删除实例数
	 */
	private int active(String type) {
		return db
			.fetchSingle("select count(*) from ont_object_instance where type_id=? and deleted_at is null",
					UUID.fromString(type))
			.get(0, Integer.class);
	}

	/**
	 * @param id 订单标识
	 * @return 库中已提交的客户属性，未设置时为空
	 */
	private String client(String id) {
		return db.fetchSingle("select properties->>'client' from ont_object_instance where id=?", UUID.fromString(id))
			.get(0, String.class);
	}

	/**
	 * @param id 订单标识
	 * @return 已提交的对象事件数
	 */
	private int events(String id) {
		return db.fetchSingle("select count(*) from ont_object_event where instance_id=?", UUID.fromString(id))
			.get(0, Integer.class);
	}

}
