package io.ontoaxis.app;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionRequestDTO;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 通过真实 MVC、PostgreSQL 和授权链核验人工动作，使用固定目录替代外部身份服务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ActionFixtures {

	private static final String ACTION = "/api/object/action";

	private static final String REVIEW = "/api/automation/action-review";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	private final Consumer<String> login;

	private final DSLContext db;

	/**
	 * @param context 隔离的业务库
	 * @param login 切换测试身份
	 */
	ActionFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
		this.db = context.getBean(DSLContext.class);
	}

	/**
	 * @param actor 已初始化的管理员
	 */
	void verify(AuthenticatedIdentity actor) {
		String orders = ObjectLinkFixtures.type(context, "ActionOrder");
		String customers = ObjectLinkFixtures.type(context, "ActionCustomer");
		String create = define("CreateOrder", "CREATE", orders, "", "", "");
		String edit = define("EditOrder", "EDIT", orders, "", "", "");
		String delete = define("DeleteOrder", "DELETE", orders, "", "", "");
		String customer = define("CreateCustomer", "CREATE", customers, "", "", "");
		String newOrder = request("", 0, Map.of("number", "A-1"));
		assertThat(call(create + "/preview", newOrder).at("/after/number").asString()).isEqualTo("A-1");
		assertThat(db.fetchSingle("select count(*) from ont_object_instance").get(0, Integer.class)).isZero();
		var first = call(create + "/execute", newOrder);
		assertThat(first.get("status").asString()).isEqualTo("SUCCEEDED");
		assertThat(call(create + "/execute", newOrder)).isEqualTo(first);
		http(context, create + "/execute", newOrder.replace("A-1", "A-2"), 409);
		String order = first.at("/result/objectId").asString();
		String detail = "/api/object/instance/" + orders + "/" + order + "/detail";
		assertThat(call(detail, null).at("/instance/properties/number").asString()).isEqualTo("A-1");
		http(context, edit + "/preview", request(order, 1, Map.of("number", "override")), 422);
		// 强制事件落库失败，实例和投影必须回滚，独立事务仍应保存失败记录。
		String rollback = request(order, 1, Map.of("client", "rollback"));
		db.execute("alter table ont_object_event add constraint forbid_action_update check (kind<>'UPDATE') not valid");
		try {
			http(context, edit + "/execute", rollback, 409);
		}
		finally {
			db.execute("alter table ont_object_event drop constraint forbid_action_update");
		}
		assertThat(call(detail, null).at("/instance/version").asInt()).isOne();
		assertThat(call(ACTION + "/runs/" + JSON.readTree(rollback).get("requestId").asString(), null).get("status")
			.asString()).isEqualTo("FAILED");
		var changed = call(edit + "/execute", request(order, 1, Map.of("client", "draft")));
		assertThat(changed.at("/result/objectVersion").asLong()).isEqualTo(2);
		String stale = request(order, 1, Map.of("client", "stale"));
		http(context, edit + "/execute", stale, 409);
		assertThat(call(ACTION + "/runs/" + JSON.readTree(stale).get("requestId").asString(), null).get("status")
			.asString()).isEqualTo("FAILED");
		verifyReview(actor, orders, order, edit, detail);
		String target = call(customer + "/execute", request("", 0, Map.of("number", "alice"))).at("/result/objectId")
			.asString();
		String relation = call("/api/object/link/create",
				"""
						{"version":0,"definition":{"code":"ActionOrderCustomer","forwardName":"归属","reverseName":"订单","description":"",
						"mode":"FOREIGN_KEY","cardinality":"MANY_TO_ONE","sourceTypeId":"%s","targetTypeId":"%s",
						"sourceField":"client","targetField":"number","datasetId":"","revision":0,"attributes":{}}}
						"""
					.formatted(orders, customers))
			.get("id")
			.asString();
		String add = define("AssignCustomer", "LINK", orders, relation, "", "");
		String remove = define("RemoveCustomer", "UNLINK", orders, relation, "", "");
		String linked = linkRequest(order, 4, target, "");
		var link = call(add + "/execute", linked);
		assertThat(link.at("/result/after/client").asString()).isEqualTo("alice");
		assertThat(call(add + "/execute", linked)).isEqualTo(link);
		http(context, "/api/object/link/instances/" + link.at("/result/linkId").asString() + "/unlink",
				"{\"version\":1}", 409);
		String filter = "/api/object/link/instances?outgoingOnly=true&objectId=";
		assertThat(call(filter + order, null).get("total").asInt()).isOne();
		assertThat(call(filter + target, null).get("total").asInt()).isZero();
		assertThat(call("/api/object/link/list?outgoingOnly=true&objectTypeId=" + customers, null).get("total").asInt())
			.isZero();
		http(context, delete + "/execute", request(order, 5, Map.of()), 409);
		http(context, edit + "/execute", request(order, 5, Map.of("client", "other")), 409);
		var unlinked = call(remove + "/execute", linkRequest(order, 5, target, link.at("/result/linkId").asString()));
		assertThat(unlinked.at("/result/objectVersion").asLong()).isEqualTo(6);
		assertThat(call(delete + "/execute", request(order, 6, Map.of())).get("status").asString())
			.isEqualTo("SUCCEEDED");
		http(context, detail, null, 404);
		assertThat(call(ACTION + "/runs?objectId=" + target, null).get("total").asInt()).isGreaterThanOrEqualTo(3);
		assertThat(db
			.fetchSingle("select count(*) from ont_object_event where instance_id=? and action_request_id is not null",
					UUID.fromString(order))
			.get(0, Integer.class)).isEqualTo(7);
		assertThat(db.fetchSingle("select count(*) from ont_graph_event where entity_id=?", UUID.fromString(order))
			.get(0, Integer.class)).isEqualTo(7);
		assertThat(call(ACTION + "/runs?objectId=" + order, null).get("total").asInt()).isGreaterThan(6);
		verifyConcurrentEdit(create, edit, actor);
		verifyReferences(customers, target);
	}

	/**
	 * @param create 创建订单入口
	 * @param edit 修改订单入口
	 * @param actor 已授权业务主体
	 */
	private void verifyConcurrentEdit(String create, String edit, AuthenticatedIdentity actor) {
		String object = call(create + "/execute", request("", 0, Map.of("number", "A-2"))).at("/result/objectId")
			.asString();
		var service = context.getBean(io.ontoaxis.object.service.impl.DefaultActionExecutionService.class);
		var start = new java.util.concurrent.CountDownLatch(1);
		try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
			var results = List.of("first", "second")
				.stream()
				.map(value -> java.util.concurrent.CompletableFuture.supplyAsync(() -> {
					try {
						start.await();
						var command = JSON.readValue(request(object, 1, Map.of("client", value)),
								ActionRequestDTO.class);
						return service.execute(actor, edit.substring(edit.lastIndexOf('/') + 1), command).status();
					}
					catch (io.ontoaxis.core.exception.BusinessException failure) {
						assertThat(failure.status()).isEqualTo(409);
						return "CONFLICT";
					}
					catch (InterruptedException interrupted) {
						Thread.currentThread().interrupt();
						throw new AssertionError(interrupted);
					}
				}, pool))
				.toList();
			start.countDown();
			assertThat(results.stream().map(java.util.concurrent.CompletableFuture::join).toList())
				.containsExactlyInAnyOrder("SUCCEEDED", "CONFLICT");
		}
	}

	/**
	 * 验证申请本人不得审批，审核结论不可篡改，执行冲突不撤销审核。
	 * @param actor 申请人
	 * @param type 类型
	 * @param order 订单
	 * @param edit 直接编辑入口
	 * @param detail 详情地址
	 */
	private void verifyReview(AuthenticatedIdentity actor, String type, String order, String edit, String detail) {
		prepareReviewer(actor);
		assertThat(http(context, REVIEW + "/reviewers?q=selected", null, 200)).contains("selected");
		String reviewed = define("ReviewedChange", "EDIT", type, "", "selected", "draft");
		String check = "/api/lineage/permissions?actionId=" + reviewed.substring(reviewed.lastIndexOf('/') + 1);
		assertThat(call(check, null).at("/action/status").asString()).isEqualTo("UNKNOWN");
		String selected = check + "&objectId=" + order;
		var diagnosis = call(selected, null).get("action");
		assertThat(diagnosis.get("status").asString()).isEqualTo("PASSED");
		assertThat(diagnosis.get("requiresReview").asBoolean()).isTrue();
		assertThat(diagnosis.toString()).doesNotContain("draft", "selected", order);
		http(context, selected + "&subject=selected", null, 422);
		assertThat(call(check + "&subject=selected", null).at("/action/status").asString()).isEqualTo("BLOCKED");
		String pending = request(order, 2, Map.of("client", "approved"));
		var submitted = call(reviewed + "/execute", pending);
		assertThat(submitted.get("status").asString()).isEqualTo("PENDING");
		assertThat(call(reviewed + "/execute", pending)).isEqualTo(submitted);
		assertThat(call(detail, null).at("/instance/properties/client").asString()).isEqualTo("draft");
		String approve = "{\"approve\":true,\"comment\":\"同意\"}";
		String reject = "{\"approve\":false,\"comment\":\"退回\"}";
		String decide = REVIEW + "/" + submitted.get("id").asString() + "/decide";
		http(context, decide, approve, 404);
		String stale = call(reviewed + "/execute", request(order, 2, Map.of("client", "stale"))).get("id").asString();
		String rejected = call(reviewed + "/execute", request(order, 2, Map.of("client", "deny"))).get("id").asString();
		login.accept("selected");
		http(context, edit + "/execute", request(order, 2, Map.of("client", "forbidden")), 403);
		assertThat(call(REVIEW + "/list", null).get("total").asInt()).isEqualTo(3);
		http(context, decide, approve, 200);
		http(context, decide, approve, 200);
		http(context, decide, reject, 409);
		http(context, REVIEW + "/" + stale + "/decide", approve, 200);
		http(context, REVIEW + "/" + rejected + "/decide", reject, 200);
		assertThat(http(context, REVIEW + "/list", null, 200)).contains("APPROVED", "FAILED", "REJECTED", "SUCCEEDED");
		login.accept(actor.subject());
		assertThat(call(ACTION + "/runs/" + rejected, null).get("message").asString()).contains("退回");
		assertThat(call(detail, null).at("/instance/properties/client").asString()).isEqualTo("approved");
		assertThat(call(selected, null).at("/action/status").asString()).isEqualTo("BLOCKED");
		http(context, reviewed + "/preview", request(order, 3, Map.of("client", "retry")), 409);
		assertThat(
				call(edit + "/execute", request(order, 3, Map.of("client", ""))).at("/result/objectVersion").asLong())
			.isEqualTo(4);
	}

	/** 引用属性和显式关系分别约束对象删除。 */
	private void verifyReferences(String customers, String target) {
		var type = ObjectLinkFixtures.type(context, "CustomerRef", customers);
		String add = define("CreateRef", "CREATE", type, "", "", "");
		String edit = define("EditRef", "EDIT", type, "", "", "");
		String delete = define("DeleteCustomer", "DELETE", customers, "", "", "");
		String owner = call(add + "/execute", request("", 0, Map.of("number", "ref"))).at("/result/objectId")
			.asString();
		call(edit + "/execute", request(owner, 1, Map.of("client", "alice")));
		http(context, delete + "/execute", request(target, 1, Map.of()), 409);
		call(edit + "/execute", request(owner, 2, Map.of("client", "")));
		assertThat(call(delete + "/execute", request(target, 1, Map.of())).get("status").asString())
			.isEqualTo("SUCCEEDED");
	}

	/** 初始化有审核权限、无动作执行权限的独立审核人。 */
	void prepareReviewer(AuthenticatedIdentity actor) {
		prepareReviewer(actor, "selected");
	}

	/** 为同一次审批链配置多个独立身份。 */
	void prepareReviewer(AuthenticatedIdentity actor, String... subjects) {
		for (String subject : subjects)
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(actor.issuer(), subject, subject));
		var role = context.getBean(RoleManagementService.class)
			.createRole("order_reviewer", "订单审核", true, BusinessWriteFixtures.metadata());
		context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(), List.of("object:action:review"), BusinessWriteFixtures.metadata());
		context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(subjects), BusinessWriteFixtures.metadata());
	}

	/** 创建对象动作，供人工和自动化入口共用。 */
	String define(String code, String effect, String type, String link, String reviewer, String condition) {
		String fields = switch (effect) {
			case "CREATE" -> "[\"number\"]";
			case "EDIT" -> "[\"client\"]";
			default -> "[]";
		};
		var body = """
				{"version":0,"definition":{"code":"%s","name":"%s","description":"","status":"ACTIVE","typeId":"%s",
				"effect":"%s","linkTypeId":"%s","parameters":%s,"required":[],"defaults":{},
				"conditionField":"%s","conditionValue":"%s","reviewer":"%s"}}
				""".formatted(code, code, type, effect, link, fields, condition.isEmpty() ? "" : "client", condition,
				reviewer);
		return ACTION + "/" + call(ACTION + "/create", body).get("id").asString();
	}

	/** 生成包含独立幂等标识的动作请求。 */
	String request(String object, long version, Map<String, String> values) {
		return JSON.writeValueAsString(
				new ActionRequestDTO(UUID.randomUUID().toString(), 1, object, version, "", 0, "", 0, values));
	}

	/**
	 * @param object 来源实例
	 * @param version 来源实例版本
	 * @param target 初始版本的目标实例
	 * @param link 关联标识，创建时传空串
	 * @return 带两端版本及独立幂等键的关联命令
	 */
	String linkRequest(String object, long version, String target, String link) {
		return JSON.writeValueAsString(new ActionRequestDTO(UUID.randomUUID().toString(), 1, object, version, target, 1,
				link, link.isEmpty() ? 0 : 1, Map.of()));
	}

	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

}
