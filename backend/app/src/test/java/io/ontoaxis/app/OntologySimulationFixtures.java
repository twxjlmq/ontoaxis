package io.ontoaxis.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.OntologyEditDTO;
import io.ontoaxis.object.dto.OntologyReadDTO;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.object.service.ObjectPropertyReader;
import io.ontoaxis.object.service.ObjectSetReader;
import io.ontoaxis.object.service.OntologySimulationService;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 通过真实 PostgreSQL、业务代理和 HTTP 校验隔离场景、Logic 编辑和评估。全部步骤使用本地动作和属性读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class OntologySimulationFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String LOGIC = "/api/aip/logic";

	private static final String SUITES = "/api/aip/evals/suites";

	private static final String RUN = """
			{"release":1,"inputs":{"orderNo":"web-order","clientName":"web-client"},"confirmed":true}
			""";

	private final AssertableApplicationContext context;

	private final ActionFixtures actions;

	private final DSLContext db;

	/**
	 * @param context 隔离业务库对应的 Spring 上下文
	 * @param login 测试身份切换入口
	 */
	OntologySimulationFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.actions = new ActionFixtures(context, login);
		this.db = context.getBean(DSLContext.class);
	}

	/**
	 * @param actor 已初始化的负责人
	 */
	void verify(AuthenticatedIdentity actor) {
		String orders = ObjectLinkFixtures.type(this.context, "ScenarioOrder");
		String customers = ObjectLinkFixtures.type(this.context, "ScenarioCustomer");
		String create = action("CreateOrder", "CREATE", orders, "", "");
		String edit = action("EditOrder", "EDIT", orders, "", "");
		verifyTransactions(actor, orders, customers, create, edit);
		String definition = definition(orders, create, edit);
		String path = publish(definition);
		Object[] baseline = counts();
		verifyPreview(path, definition);
		verifyEvaluation(path);
		new SharedScenarioFixtures(this.context).verify(actor, orders, path);
		new ObservationFixtures(this.context).verify(actor);
		verifyPreparedEdit(path, orders, edit);
		this.actions.prepareReviewer(actor);
		String reviewed = action("ReviewedOrder", "EDIT", orders, "", "selected");
		String gated = publish(definition.replace(edit, reviewed).replace("录入订单", "审核订单"));
		assertThat(prepare(gated).hasNonNull("commitToken")).isFalse();
		assertThat(counts()).containsExactly(baseline);
		verifyCommit(path, orders);
	}

	/**
	 * 模拟与正式提交复用同一批命令。中间读版本不匹配或末步预览被替换时必须整批回滚。
	 * @param actor 已授权执行人
	 * @param orders 订单类型
	 * @param customers 客户类型
	 * @param create 创建订单的动作
	 * @param edit 编辑订单的动作
	 */
	private void verifyTransactions(AuthenticatedIdentity actor, String orders, String customers, String create,
			String edit) {
		var service = this.context.getBean(OntologySimulationService.class);
		String relation = call("/api/object/link/create", """
				{"version":0,"definition":{"code":"ScenarioOrderCustomer","forwardName":"归属","reverseName":"订单",
				"description":"","mode":"FOREIGN_KEY","cardinality":"MANY_TO_ONE","sourceTypeId":"%s",
				"targetTypeId":"%s","sourceField":"client","targetField":"number","datasetId":"","revision":0,
				"attributes":{}}}
				""".formatted(orders, customers)).get("id").asString();
		String customer = action("CreateCustomer", "CREATE", customers, "", "");
		String link = action("LinkCustomer", "LINK", orders, relation, "");
		String unlink = action("UnlinkCustomer", "UNLINK", orders, relation, "");
		String delete = action("DeleteOrder", "DELETE", orders, "", "");
		var edits = List.of(command(create, "", "", "", Map.of("number", "order")),
				command(customer, "", "", "", Map.of("number", "customer")), command(link, "@1", "@2", "", Map.of()),
				command(unlink, "@1", "@2", "@3", Map.of()), command(edit, "@1", "", "", Map.of("client", "edited")),
				command(delete, "@1", "", "", Map.of()));
		var before = counts();
		Long revision = verifyQueries(actor, orders, edits, service);
		assertThat(counts()).containsExactly(before);
		var preview = service.simulate(actor, edits);
		assertThat(service.simulate(actor, edits)).isEqualTo(preview);
		assertThat(preview.getFirst().objectId()).isEqualTo("@1");
		assertThat(preview.get(2).linkId()).isEqualTo("@3");
		assertThat(service.read(actor, edits.subList(0, 3), orders, "@1", 2).properties()).containsEntry("client",
				"customer");
		assertThat(service.read(actor, edits.subList(0, 5), orders, "@1", 4).properties()).containsEntry("client",
				"edited");
		assertThatThrownBy(() -> service.read(actor, edits, orders, "@1", 0)).isInstanceOf(BusinessException.class);
		assertThat(counts()).containsExactly(before);

		var stale = List.of(new OntologyReadDTO(3, orders, "@1", 3));
		assertThatThrownBy(() -> service.verify(actor, edits, preview, stale)).isInstanceOf(BusinessException.class);
		assertThat(counts()).containsExactly(before);
		assertThatThrownBy(() -> service.commit(actor, edits, preview, stale)).isInstanceOf(BusinessException.class);
		assertThat(counts()).containsExactly(before);
		var changed = new ArrayList<>(preview);
		changed.set(5, preview.getFirst());
		assertThatThrownBy(() -> service.commit(actor, edits, changed)).hasMessageContaining("重新预览");
		assertThat(counts()).containsExactly(before);

		var reads = List.of(new OntologyReadDTO(3, orders, "@1", 2));
		service.verify(actor, edits, preview, reads);
		assertThat(counts()).containsExactly(before);
		// 独立请求在模拟读取与交付之间提交，旧场景绝不能交付混合版本。
		assertThatThrownBy(() -> service.isolated(actor, () -> {
			service.simulate(actor, edits.subList(0, 3));
			assertThat(service.revision(actor)).isEqualTo(revision);
			return CompletableFuture.supplyAsync(() -> service.commit(actor, edits, preview, reads, revision)).join();
		})).isInstanceOfSatisfying(BusinessException.class,
				error -> assertThat(error.code()).isEqualTo("ONTOLOGY_SNAPSHOT_CHANGED"));
		var results = service.commit(actor, edits, preview, reads, revision);
		assertThat(service.commit(actor, edits, preview, reads, revision)).isEqualTo(results);
		var other = List.of(command(create, "", "", "", Map.of("number", "other")));
		var otherPreview = service.simulate(actor, other);
		assertThatThrownBy(() -> service.commit(actor, other, otherPreview, List.of(), revision))
			.isInstanceOfSatisfying(BusinessException.class,
					error -> assertThat(error.code()).isEqualTo("ONTOLOGY_SNAPSHOT_CHANGED"));
		assertThat(counts()).containsExactly(6L, 2L, 6L, 1L, 8L, 8L, 0L);
		assertThat(service.read(actor, List.of(), customers, results.get(1).objectId(), 1).businessKey())
			.isEqualTo("customer");
	}

	/** 对象、成员、属性、关联共用同一组场景标识，正式提交被阻止，异常退出也能释放上下文。 */
	private Long verifyQueries(AuthenticatedIdentity actor, String orders, List<OntologyEditDTO> edits,
			OntologySimulationService service) {
		var objects = this.context.getBean(ObjectInstanceReader.class);
		var sets = this.context.getBean(ObjectSetReader.class);
		var properties = this.context.getBean(ObjectPropertyReader.class);
		var links = this.context.getBean(LinkInstanceReader.class);
		var page = new ObjectQueryDTO("", List.of(), "", false, 1, 1);
		assertThatThrownBy(() -> service.isolated(actor, () -> {
			var pair = List.of(edits.getFirst(),
					command(edits.getFirst().actionId(), "", "", "", Map.of("number", "other")));
			service.simulate(actor, pair);
			var first = objects.query(actor, orders, page).items().getFirst().id();
			assertThat(first).isIn("@1", "@2");
			for (int i = 0; i < 6; i++)
				assertThat(objects.query(actor, orders, page).items().getFirst().id()).isEqualTo(first);
			throw new IllegalStateException("中止场景");
		})).hasMessage("中止场景");
		assertThat(service.revision(actor)).isNull();
		assertThat(objects.query(actor, orders, page).total()).isZero();
		return service.isolated(actor, () -> {
			service.simulate(actor, edits.subList(0, 3));
			var row = objects.query(actor, orders, page).items().getFirst();
			assertThat(row.id()).isEqualTo("@1");
			assertThat(properties.visibleProperties(actor, orders, row.id())).containsEntry("client", "customer");
			assertThat(sets.members(actor, orders, page, 10)).containsExactlyEntriesOf(Map.of("@1", 2L));
			var link = links.instances(actor, "", row.id(), false, false, 1, 10).items().getFirst();
			assertThat(link.id()).isEqualTo("@3");
			assertThat(link.sourceId()).isEqualTo("@1");
			assertThat(link.targetId()).isEqualTo("@2");
			var outsider = new AuthenticatedIdentity(actor.issuer(), "other", "other");
			assertThatThrownBy(() -> objects.query(outsider, orders, page)).isInstanceOf(BusinessException.class);
			var result = service.simulate(actor, edits);
			assertThat(sets.countQuery(actor, orders, page)).isZero();
			assertThatThrownBy(() -> service.commit(actor, edits, result)).hasMessageContaining("不允许正式提交");
			return service.revision(actor);
		});
	}

	/** 准备操作创建再修改订单。目标读取旧值后按精确版本修改，预期变更只包含目标的编辑。 */
	private void verifyPreparedEdit(String preparation, String orders, String edit) {
		String path = publish(
				"""
						{"name":"重新分配订单","description":"","inputs":["orderId","revision","newClient"],"blocks":[
						  {"name":"previous","kind":"OBJECT_READ","resourceId":"%s","version":1,
						   "prompt":"client","model":"","bindings":{"$objectId":"orderId"}},
						  {"name":"change","kind":"ACTION","resourceId":"%s","version":1,
						   "prompt":"","model":"","bindings":{"$objectId":"orderId","$objectVersion":"revision","client":"newClient"}}],
						 "output":"previous","outputType":"STRING"}
						"""
					.formatted(orders, edit));
		String suite = call(SUITES + "/create",
				"""
						{"version":0,"definition":{"name":"编辑准备订单","targets":[
						 {"name":"重新分配","kind":"LOGIC","resourceId":"%s","release":1,
						  "bindings":{"orderId":"id","revision":"revision","newClient":"after"}}],
						 "cases":[{"name":"使用第二版","values":{"code":"temp","before":"before","after":"after","id":"@1","revision":"2"},
						 "scenario":{"mode":"ONTOLOGY","setup":[],"inputs":{},
						 "preparation":{"resourceId":"%s","release":1,"bindings":{"orderNo":"code","clientName":"before"}},
						 "expected":[{"operation":"EDIT","object":"change","properties":{"client":"after"}}]}}],
						 "metrics":[{"name":"读取原客户","matchMode":"EXACT","block":"","expectedColumn":"before","targets":[1],
						  "ignoreCase":false,"ignoreWhitespace":false}]}}
						"""
					.formatted(path.substring(LOGIC.length() + 1), preparation.substring(LOGIC.length() + 1)))
			.get("id")
			.asString();
		var result = call(SUITES + "/" + suite + "/run", """
				{"version":1,"confirmed":true,"graderConfirmed":false,"caseNumber":0,"iterations":1,"targets":[1]}
				""").at("/results/0");
		assertThat(result.get("status").asString()).isEqualTo("PASSED");
		assertThat(result.get("changes").size()).isOne();
		assertThat(result.get("preparationRequestId").asString()).isNotBlank()
			.isNotEqualTo(result.get("requestId").asString());
	}

	/**
	 * @param path 已发布函数地址
	 * @param definition 试跑工作稿
	 */
	private void verifyPreview(String path, String definition) {
		String trial = RUN.replace("\"release\":1", "\"release\":0,\"definition\":" + definition);
		String run = path + "/run";
		var edits = call(run, trial.replace("\"outputType\":\"STRING\"", "\"outputType\":\"EDITS\""));
		assertThat(edits.get("value").asString()).contains("\"effect\":\"CREATE\"", "\"effect\":\"EDIT\"");
		assertThat(edits.hasNonNull("commitToken")).isFalse();
		http(this.context, run, trial.replace("\"confirmed\":true", "\"confirmed\":true,\"prepareCommit\":true"), 422);
		for (String body : List.of(trial, RUN)) {
			var preview = call(run, body);
			assertThat(preview.get("value").asString()).isEqualTo("web-client");
			assertThat(preview.hasNonNull("commitToken")).isFalse();
			assertThat(preview.at("/edits/0/objectId").asString()).isEqualTo("@1");
			assertThat(preview.at("/edits/1/after/client").asString()).isEqualTo("web-client");
			var trace = call(path + "/runs/" + preview.get("requestId").asString() + "/trace", null);
			assertThat(trace.get("spans").toString()).contains("ACTION", "OBJECT_READ")
				.doesNotContain("web-order", "web-client");
		}
	}

	/**
	 * 同主键重复试算，错误的属性断言只影响该例。历史不能暴露对象属性值。
	 * @param path 使用真实动作的函数
	 */
	private void verifyEvaluation(String path) {
		String row = """
				{"name":"%s","values":{"code":"eval-order","client":"eval-client"},
				 "scenario":{"mode":"ONTOLOGY","setup":[],"inputs":{},"expected":[
				 {"operation":"CREATE","object":"created","properties":{"number":"eval-order"}},
				 {"operation":"EDIT","object":"assigned","properties":{"client":"%s"}}]}}
				""";
		String body = """
				{"version":0,"definition":{"name":"订单动作","targets":[
				{"name":"录入","kind":"LOGIC","resourceId":"%s","release":1,
				 "bindings":{"orderNo":"code","clientName":"client"}}],"cases":[%s,%s,%s],"metrics":[]}}
				""".formatted(path.substring(LOGIC.length() + 1), row.formatted("错误断言", "different"),
				row.formatted("非法主键", "eval-client").replace("eval-order", "x".repeat(513)),
				row.formatted("正确断言", "eval-client"));
		String suite = SUITES + "/" + call(SUITES + "/create", body).get("id").asString();
		var results = call(suite + "/run", """
				{"version":1,"confirmed":true,"graderConfirmed":false,"caseNumber":0,"iterations":2,"targets":[1]}
				""").get("results");
		assertThat(results.size()).isEqualTo(6);
		for (JsonNode result : results) {
			if (result.get("caseNumber").asInt() == 2) {
				assertThat(result.get("status").asString()).isEqualTo("ERROR");
				assertThat(result.at("/metrics/0/status").asString()).isEqualTo("ERROR");
				continue;
			}
			String status = result.get("caseNumber").asInt() == 1 ? "FAILED" : "PASSED";
			assertThat(result.get("status").asString()).isEqualTo(status);
			assertThat(result.at("/changes/0/operation").asString()).isEqualTo("CREATE");
			assertThat(result.at("/changes/1/operation").asString()).isEqualTo("EDIT");
		}
		assertThat(call(suite + "/runs", null).toString()).doesNotContain("eval-order", "eval-client");
	}

	/**
	 * 只有显式确认的令牌才允许一次性写入，普通试算和审批动作没有此入口。
	 * @param path 已发布函数地址
	 * @param orders 订单类型
	 */
	private void verifyCommit(String path, String orders) {
		var preview = prepare(path);
		String token = preview.get("commitToken").asString();
		String request = preview.get("requestId").asString();
		assertThat(token).isNotBlank();
		String body = """
				{"release":1,"requestId":"%s","commitToken":"%s","confirmed":true}
				""".formatted(request, token);
		String commit = path + "/commit";
		http(this.context, commit, body.replace("true", "false"), 422);
		http(this.context, commit, body.replace(request, UUID.randomUUID().toString()), 409);
		assertThat(counts()).containsExactly(6L, 2L, 6L, 1L, 8L, 8L, 0L);
		var saved = call(commit, body);
		String id = saved.at("/0/objectId").asString();
		assertThat(UUID.fromString(id)).isNotNull();
		assertThat(saved.at("/1/objectId").asString()).isEqualTo(id);
		http(this.context, commit, body, 409);
		assertThat(counts()).containsExactly(8L, 3L, 8L, 1L, 10L, 10L, 0L);
		var detail = call("/api/object/instance/" + orders + "/" + id + "/detail", null);
		assertThat(detail.at("/instance/properties/client").asString()).isEqualTo("web-client");
	}

	/**
	 * @param path 函数地址
	 * @return 显式请求准备提交的试算结果
	 */
	private JsonNode prepare(String path) {
		return call(path + "/run", RUN.replace("\"confirmed\":true", "\"confirmed\":true,\"prepareCommit\":true"));
	}

	/**
	 * @param type 订单对象类型
	 * @param create 创建订单动作
	 * @param edit 修改订单动作
	 * @return 通过创建步骤引用编辑并读取同一订单的工作稿
	 */
	private String definition(String type, String create, String edit) {
		return """
				{"name":"录入订单","description":"","inputs":["orderNo","clientName"],"blocks":[
				 {"name":"created","kind":"ACTION","resourceId":"%s","version":1,
				  "prompt":"","model":"","bindings":{"number":"orderNo"}},
				 {"name":"assigned","kind":"ACTION","resourceId":"%s","version":1,
				  "prompt":"","model":"","bindings":{"$objectId":"created","client":"clientName"}},
				 {"name":"clientField","kind":"OBJECT_READ","resourceId":"%s","version":1,
				  "prompt":"client","model":"","bindings":{"$objectId":"created"}}],
				 "output":"clientField","outputType":"STRING"}
				""".formatted(create, edit, type);
	}

	/**
	 * @param definition 函数工作稿
	 * @return 首次发布的函数地址
	 */
	private String publish(String definition) {
		String request = "{\"definition\":" + definition + ",\"note\":\"\"}";
		String path = LOGIC + "/" + call(LOGIC + "/create", request).at("/summary/id").asString();
		call(path + "/publish", "{\"version\":1}");
		return path;
	}

	/**
	 * @param code 动作编码
	 * @param effect 动作效果
	 * @param type 作用对象类型
	 * @param relation 关联类型或空串
	 * @param reviewer 审批人或空串
	 * @return 发布版本为一的动作标识
	 */
	private String action(String code, String effect, String type, String relation, String reviewer) {
		String path = this.actions.define(code, effect, type, relation, reviewer, "");
		return path.substring(path.lastIndexOf('/') + 1);
	}

	/**
	 * @param action 动作标识
	 * @param source 来源对象引用
	 * @param target 目标对象引用
	 * @param link 关联引用
	 * @param values 绑定参数
	 * @return 新的动作命令
	 */
	private OntologyEditDTO command(String action, String source, String target, String link,
			Map<String, String> values) {
		var request = new ActionRequestDTO(UUID.randomUUID().toString(), 1, source, 0, target, 0, link, 0, values);
		return new OntologyEditDTO(action, request);
	}

	/**
	 * @return 动作、对象、对象事件、关联、图事件、图游标和审批计数
	 */
	private Object[] counts() {
		return this.db
			.fetchSingle(
					"""
							select (select count(*) from ont_action_run), (select count(*) from ont_object_instance),
							 (select count(*) from ont_object_event), (select count(*) from ont_link_instance),
							 (select count(*) from ont_graph_event), (select coalesce(sum(head),0)::bigint from ont_graph_projection),
							 (select count(*) from ont_action_review)
							""")
			.intoArray();
	}

	/**
	 * @param path 请求地址
	 * @param body 请求体，空指针表示查询
	 * @return 成功响应的业务数据
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(this.context, path, body, 200)).get("data");
	}

}
