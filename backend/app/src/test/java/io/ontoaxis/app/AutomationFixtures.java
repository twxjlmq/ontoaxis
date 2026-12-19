package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.aip.service.impl.ExecutionHistoryService;
import io.ontoaxis.automation.dto.AutomationProgressDTO;
import io.ontoaxis.automation.service.AutomationService;
import io.ontoaxis.automation.service.impl.AutomationQueueService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.service.ObjectEventFeed;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 在真实 PG 和 MVC 上检查事件、固定函数到动作的参数传递、失败恢复以及通知幂等。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AutomationFixtures {

	private static final String ROOT = "/api/automation/rule";

	private static final String FIRST = "{\"version\":1}";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	private final DSLContext db;

	private final AutomationService automation;

	private final ActionFixtures actions;

	private final Consumer<String> login;

	/** 配置隔离业务库与测试身份。 */
	AutomationFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
		this.db = context.getBean(DSLContext.class);
		this.automation = context.getBean(AutomationService.class);
		this.actions = new ActionFixtures(context, login);
	}

	/** 在隔离库回拨调度游标，模拟停机、重复扫描、冷却、按级放行与按条件执行。 */
	void advanced(AuthenticatedIdentity actor) {
		actions.prepareReviewer(actor, "selected", "second");
		String type = ObjectLinkFixtures.type(context, "PlanOrder");
		String create = actions.define("PlanCreate", "CREATE", type, "", "", "");
		String edit = actions.define("PlanEdit", "EDIT", type, "", "", "");
		String function = call("/api/logic/function/create", """
				{"version":0,"definition":{"code":"NormalizeOrder","name":"转换为大写","description":"",
				"inputs":[{"name":"key","type":"STRING","description":""}],
				"blocks":[{"name":"formatted","operator":"UPPER","arguments":[{"kind":"REF","value":"key"}]}],
				"outputType":"STRING","tests":[]}}
				""").at("/summary/id").asString();
		call("/api/logic/function/" + function + "/publish", FIRST);
		String plan = """
				{"version":0,"definition":{"name":"订单计划","description":"","triggerType":"TIME","sourceId":"",
				"eventKind":"TIME","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				"functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,"actionId":"","actionVersion":0,
				"parameters":{},"notification":"","cooldownSeconds":3600,
				"schedule":{"frequency":"INTERVAL","minutes":1,"time":"09:00","weekday":1,"zone":"Asia/Shanghai",
				"missed":"LATEST","thresholdOperator":"GTE","threshold":1},"steps":[
				{"key":"normalize","name":"标准化","kind":"FUNCTION","refId":"%s","version":1,
				"bindings":{"key":"test"},"requireTrue":false,"text":"","reviewers":[],"condition":"","expected":""},
				{"key":"skip","name":"不匹配","kind":"NOTIFY","refId":"","version":0,"bindings":{},"requireTrue":false,
				"text":"不应发送","reviewers":[],"condition":"normalize","expected":"OTHER"},
				{"key":"review","name":"两级审批","kind":"APPROVAL","refId":"","version":0,"bindings":{},"requireTrue":false,
				"text":"","reviewers":["selected","second"],"condition":"normalize","expected":"TEST"},
				{"key":"create","name":"创建订单","kind":"ACTION","refId":"%s","version":1,
				"bindings":{"number":"$step.normalize"},"requireTrue":false,"text":"","reviewers":[],"condition":"","expected":""},
				{"key":"notice","name":"完成提醒","kind":"NOTIFY","refId":"","version":0,"bindings":{},"requireTrue":false,
				"text":"已处理订单","reviewers":[],"condition":"","expected":""}]}}
				"""
			.formatted(function, create.substring(create.lastIndexOf('/') + 1));
		http(context, ROOT + "/create", plan.replace("\"FUNCTION\"", "\"WRONG\""), 400);
		String path = ROOT + "/" + call(ROOT + "/create", plan).at("/summary/id").asString();
		assertThat(call(path + "/preview", FIRST).get("matched").asBoolean()).isTrue();
		assertThat(count("select count(*) from ont_automation_approval")).isZero();
		call(path + "/publish", FIRST);
		due();
		var run = call(path + "/runs", null).at("/items/0");
		assertThat(run.get("status").asString()).as(run.toString()).isEqualTo("PENDING");
		assertThat(run.at("/steps/1/status").asString()).isEqualTo("SKIPPED");
		assertThat(run.toString()).doesNotContain("TEST");
		long computations = count("select count(*) from ont_logic_run");
		String approvalRoot = "/api/automation/approval";
		login.accept("selected");
		var approval = call(approvalRoot + "/list", null).at("/items/0");
		assertThat(approval.at("/followingSteps/0").asString()).isEqualTo("创建订单");
		String decide = approvalRoot + "/" + approval.get("id").asString() + "/decide";
		String agree = "{\"approve\":true,\"comment\":\"同意\"}";
		login.accept("second");
		http(context, decide, agree, 404);
		login.accept("selected");
		http(context, decide, agree, 200);
		http(context, decide, agree, 200);
		login.accept(actor.subject());
		resume();
		assertThat(count("select count(*) from ont_object_instance")).isZero();
		login.accept("second");
		http(context, decide, agree, 200);
		login.accept(actor.subject());
		resume();
		var finished = call(path + "/runs", null).at("/items/0");
		assertThat(finished.get("status").asString()).as(finished.toString()).isEqualTo("SUCCEEDED");
		assertThat(count("select count(*) from ont_logic_run")).isEqualTo(computations);
		assertThat(count("select count(*) from ont_automation_step where output_value is not null")).isZero();
		assertThat(count("select count(*) from ont_object_instance where properties->>'number'='TEST'")).isOne();
		assertThat(count("select count(*) from sys_notification where kind='AUTOMATION'")).isOne();
		// 向前移动已完成的测试时隙，确保新时隙仍在冷却期。
		shiftSlot();
		due();
		assertThat(count("select count(*) from ont_automation_run where message like '%冷却%'")).isOne();
		shiftSlot();
		db.execute("update ont_automation_run set admitted_at=now()-interval '2 hours' where admitted_at is not null");
		due();
		login.accept("selected");
		var another = call(approvalRoot + "/list", null).at("/items/0/id").asString();
		http(context, approvalRoot + "/" + another + "/decide", "{\"approve\":false,\"comment\":\"拒绝\"}", 200);
		login.accept(actor.subject());
		resume();
		assertThat(count("select count(*) from ont_automation_step where status='REJECTED'")).isOne();
		assertThat(count("select count(*) from ont_automation_step where output_value is not null")).isZero();
		assertThat(count("select count(*) from ont_object_instance")).isOne();
		call(path + "/disable", "{\"version\":2}");
		verifyThreshold(type, function);
		verifyWrites(actor, type, create, edit);
	}

	/** 函数计算当前对象数量与给定基数的差，集合查询与普通参数独立绑定。 */
	void objectSets(AuthenticatedIdentity actor) {
		actions.prepareReviewer(actor);
		String type = ObjectLinkFixtures.type(context, "MonitoredOrder");
		String create = actions.define("AddOrder", "CREATE", type, "", "", "");
		order(create, "skip");
		order(create, "active");
		String function = call("/api/logic/function/create", """
				{"version":0,"definition":{"code":"CountDelta","name":"订单数量变化","description":"",
				"inputs":[{"name":"orders","type":"OBJECT_SET","typeId":"%s","description":""},
				{"name":"baseline","type":"NUMBER","description":""}],
				"blocks":[{"name":"current","operator":"SET_COUNT","arguments":[{"kind":"REF","value":"orders"}]},
				{"name":"delta","operator":"SUBTRACT","arguments":[{"kind":"REF","value":"current"},
				{"kind":"REF","value":"baseline"}]}],"outputType":"NUMBER","tests":[]}}
				""".formatted(type)).at("/summary/id").asString();
		call("/api/logic/function/" + function + "/publish", FIRST);
		verifySetSources(type, function);
		verifySetAfterApproval(actor, type, function, create);
		verifySetMembers(type, function, create);
	}

	/** 验证对象事件只传一条，定时任务显式选用全部。非法或错误类型的来源不得降级。 */
	private void verifySetSources(String type, String function) {
		String body = """
				{"version":0,"definition":{"name":"%s","description":"","triggerType":"%s","sourceId":"%s",
				"eventKind":"%s","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				"functionId":"%s","functionRelease":1,"inputs":{"orders":"%s","baseline":"0"},"requireTrue":false,
				"actionId":"","actionVersion":0,"parameters":{},"notification":""%s}}
				""";
		String schedule = """
				,"schedule":{"frequency":"INTERVAL","minutes":1,"time":"09:00","weekday":1,"zone":"Asia/Shanghai",
				"missed":"LATEST","thresholdOperator":"GTE","threshold":1}
				""";
		String single = body.formatted("事件订单", "OBJECT", type, "CREATE", function, "$object", "");
		String eventPath = ROOT + "/" + call(ROOT + "/create", single).at("/summary/id").asString();
		assertThat(call(eventPath + "/preview", FIRST).get("result").asString()).isEqualTo("1");
		String all = body.formatted("全部订单", "TIME", "", "TIME", function, "$all." + type, schedule);
		String path = ROOT + "/" + call(ROOT + "/create", all).at("/summary/id").asString();
		assertThat(call(path + "/preview", FIRST).get("result").asString()).isEqualTo("2");
		call(path + "/publish", FIRST);
		due();
		assertThat(call(path + "/runs", null).at("/items/0/status").asString()).isEqualTo("SUCCEEDED");
		call(path + "/disable", "{\"version\":2}");
		for (String source : new String[] { "$set", "$object", "$all." + UUID.randomUUID(), "0" }) {
			String rule = body.formatted("无效来源" + UUID.randomUUID(), "TIME", "", "TIME", function, source, schedule);
			String invalid = ROOT + "/" + call(ROOT + "/create", rule).at("/summary/id").asString();
			http(context, invalid + "/preview", FIRST, 422);
			http(context, invalid + "/publish", FIRST, 422);
		}
	}

	/** 首次取样一条，等待中再加入一条。审批后差值应为一，既不能重取基数，也不能放宽筛选。 */
	private void verifySetAfterApproval(AuthenticatedIdentity actor, String type, String function, String create) {
		String body = """
				{"version":0,"definition":{"name":"待审订单","description":"","triggerType":"OBJECT_SET","sourceId":"%s",
				"eventKind":"OBJECT_SET","matchMode":"EVERY","field":"number","operator":"NE","expected":"skip",
				"functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,"actionId":"","actionVersion":0,
				"parameters":{},"notification":"","schedule":{"frequency":"INTERVAL","minutes":1,"time":"09:00",
				"weekday":1,"zone":"Asia/Shanghai","missed":"LATEST","thresholdOperator":"GTE","threshold":1},
				"steps":[{"key":"review","name":"审核","kind":"APPROVAL","refId":"","version":0,"bindings":{},
				"requireTrue":false,"text":"","reviewers":["selected"],"condition":"","expected":""},
				{"key":"change","name":"订单增量","kind":"FUNCTION","refId":"%s","version":1,
				"bindings":{"orders":"$set","baseline":"$count"},"requireTrue":false,
				"text":"","reviewers":[],"condition":"","expected":""},
				{"key":"notice","name":"增量确认","kind":"NOTIFY","refId":"","version":0,"bindings":{},
				"requireTrue":false,"text":"新增一条","reviewers":[],"condition":"change","expected":"1"}]}}
				""".formatted(type, function);
		String path = ROOT + "/" + call(ROOT + "/create", body).at("/summary/id").asString();
		assertThat(call(path + "/preview", FIRST).get("result").asString()).isEqualTo("0");
		call(path + "/publish", FIRST);
		due();
		assertThat(call(path + "/runs", null).at("/items/0/status").asString()).isEqualTo("PENDING");
		order(create, "added");
		login.accept("selected");
		String root = "/api/automation/approval";
		String id = call(root + "/list", null).at("/items/0/id").asString();
		http(context, root + "/" + id + "/decide", "{\"approve\":true,\"comment\":\"同意\"}", 200);
		login.accept(actor.subject());
		resume();
		assertThat(count("select count(*) from ont_automation_run where sample_count=1 and status='SUCCEEDED'"))
			.isOne();
		assertThat(count("select count(*) from sys_notification where kind='AUTOMATION'")).isOne();
		assertThat(count("select count(*) from ont_automation_step where output_value is not null")).isZero();
		call(path + "/disable", "{\"version\":2}");
	}

	/**
	 * @param type 测试对象类型
	 * @param function 已发布的计数函数
	 * @param create 新增对象动作
	 */
	private void verifySetMembers(String type, String function, String create) {
		String first = order(create, "memberA");
		String second = order(create, "memberB");
		String body = """
				{"typeId":"%s","name":"固定订单","kind":"STATIC","description":"","version":0,
				"query":{"search":"","filters":[],"sort":"","descending":false,"page":1,"pageSize":20},"ids":["%s","%s"]}
				"""
			.formatted(type, first, second);
		String setId = call("/api/object/set/create", body).at("/summary/id").asString();
		String set = "/api/object/set/" + setId;
		String binding = """
				,"setId":"%s","setVersion":1
				""".formatted(setId);
		String each = memberRule(type, function, "EACH", "$set", binding);
		assertThat(call(each + "/preview", FIRST).get("result").asString()).isEqualTo("2");
		call(each + "/publish", FIRST);
		http(context, set + "/delete", FIRST, 409);
		call(set + "/update", body.replace("\"version\":0", "\"version\":1").replace(",\"" + second + "\"", ""));
		due();
		assertThat(count("select count(*) from ont_automation_run where kind='SET_EACH' and status='SUCCEEDED'"))
			.isEqualTo(2);
		db.execute("update ont_automation_run set position_no=position_no-5 where kind='SET_EACH'");
		due();
		assertThat(count("select count(*) from ont_automation_run where kind='SET_EACH' and status='SKIPPED'"))
			.isEqualTo(2);
		verifyPendingSetRelease(type, function, each, set);
		String enter = memberRule(type, function, "ENTER", "$object", "");
		String exit = memberRule(type, function, "EXIT", "$object", binding);
		call(enter + "/publish", FIRST);
		call(exit + "/publish", FIRST);
		due();
		assertThat(count("select count(*) from ont_automation_run where kind in ('SET_ENTER','SET_EXIT')")).isZero();
		String added = order(create, "memberC");
		String delete = actions.define("RemoveMember", "DELETE", type, "", "", "");
		call(delete + "/execute", actions.request(second, 1, Map.of()));
		due();
		assertThat(call(enter + "/runs", null).at("/items/0/eventId").asString()).isEqualTo(added);
		assertThat(call(exit + "/runs", null).at("/items/0/eventId").asString()).isEqualTo(second);
		assertThat(count(
				"select count(*) from ont_automation_run where kind in ('SET_ENTER','SET_EXIT') and status='SUCCEEDED'"))
			.isEqualTo(2);
		call(enter + "/disable", "{\"version\":2}");
		call(exit + "/disable", "{\"version\":2}");
		http(context, set + "/delete", "{\"version\":2}", 200);
	}

	/** 停用再改版后，旧版在途任务仍保护集合。完成后新发布的无绑定版本不再阻止删除。 */
	private void verifyPendingSetRelease(String type, String function, String each, String set) {
		db.execute("update ont_automation_run set position_no=position_no-10 where kind='SET_EACH'");
		db.execute("update ont_automation_rule set cursor_no=cursor_no-8,next_poll_at=now() where enabled");
		assertThat(context.getBean(AutomationQueueService.class).collect(20)).isOne();
		assertThat(count("select count(*) from ont_automation_run where kind='SET_EACH' and status='QUEUED'"))
			.isEqualTo(2);
		call(each + "/disable", "{\"version\":2}");
		http(context, set + "/delete", "{\"version\":2}", 409);
		call(each + "/update",
				memberDefinition(type, function, "EACH", "$set", "").replace("\"version\":0", "\"version\":3"));
		call(each + "/publish", "{\"version\":4}");
		for (String state : java.util.List.of("RUNNING", "PENDING", "RETRY")) {
			db.execute("update ont_automation_run set status=? where kind='SET_EACH' and evaluated_at is null", state);
			http(context, set + "/delete", "{\"version\":2}", 409);
		}
		automation.dispatch();
		assertThat(count(
				"select count(*) from ont_automation_run where kind='SET_EACH' and release_no=1 and status='SKIPPED'"))
			.isEqualTo(4);
		call(each + "/disable", "{\"version\":5}");
	}

	/**
	 * @param type 绑定类型
	 * @param function 已发布函数
	 * @param mode 成员触发方式
	 * @param input 函数集合来源
	 * @param binding 已保存集合，可为空串
	 * @return 已创建的规则路径
	 */
	private String memberRule(String type, String function, String mode, String input, String binding) {
		String body = memberDefinition(type, function, mode, input, binding);
		return ROOT + "/" + call(ROOT + "/create", body).at("/summary/id").asString();
	}

	/**
	 * @return 逐对象触发的规则定义，支持替换计划中的集合来源
	 */
	private String memberDefinition(String type, String function, String mode, String input, String binding) {
		return """
				{"version":0,"definition":{"name":"成员触发 %s","description":"","triggerType":"OBJECT_SET","sourceId":"%s",
				"eventKind":"OBJECT_SET","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				"functionId":"%s","functionRelease":1,"inputs":{"orders":"%s","baseline":"0"},"requireTrue":false,
				"actionId":"","actionVersion":0,"parameters":{},"notification":"","cooldownSeconds":600,
				"schedule":{"frequency":"INTERVAL","minutes":1,"time":"09:00","weekday":1,"zone":"Asia/Shanghai",
				"missed":"LATEST","thresholdOperator":"GTE","threshold":0,"memberMode":"%s"%s}}}
				""".formatted(mode, type, function, input, mode, binding);
	}

	/** 集合只统计符合属性条件的对象，持续满足不会重复进入。 */
	private void verifyThreshold(String type, String function) {
		String body = """
				{"version":0,"definition":{"name":"库存监测","description":"","triggerType":"OBJECT_SET","sourceId":"%s",
				"eventKind":"OBJECT_SET","matchMode":"ENTER","field":"number","operator":"EQ","expected":"TEST",
				"functionId":"%s","functionRelease":1,"inputs":{"key":"$count"},"requireTrue":false,
				"actionId":"","actionVersion":0,"parameters":{},"notification":"",
				"schedule":{"frequency":"INTERVAL","minutes":1,"time":"09:00","weekday":1,"zone":"Asia/Shanghai",
				"missed":"LATEST","thresholdOperator":"GTE","threshold":1}}}
				""".formatted(type, function);
		String path = ROOT + "/" + call(ROOT + "/create", body).at("/summary/id").asString();
		assertThat(call(path + "/preview", FIRST).get("result").asString()).isEqualTo("1");
		call(path + "/publish", FIRST);
		due();
		shiftSlot();
		due();
		assertThat(count("select count(*) from ont_automation_run where sample_count=1 and status='SUCCEEDED'"))
			.isOne();
		assertThat(count("select count(*) from ont_automation_run where sample_count=1 and status='SKIPPED'")).isOne();
		call(path + "/disable", "{\"version\":2}");
	}

	/** 并发判定只接纳一次。同一对象上的第二次修改须延续第一次成功写入后的版本。 */
	private void verifyWrites(AuthenticatedIdentity actor, String type, String create, String edit) {
		String body = """
				{"version":0,"definition":{"name":"并发更新","description":"","triggerType":"OBJECT","sourceId":"%s",
				"eventKind":"CREATE","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				"functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,"actionId":"","actionVersion":0,
				"parameters":{},"notification":"","cooldownSeconds":60,"steps":[
				{"key":"first","name":"初次写入","kind":"ACTION","refId":"%s","version":1,
				"bindings":{"client":"one"},"requireTrue":false,"text":"","reviewers":[],"condition":"","expected":""},
				{"key":"second","name":"再次写入","kind":"ACTION","refId":"%s","version":1,
				"bindings":{"client":"two"},"requireTrue":false,"text":"","reviewers":[],"condition":"","expected":""}]}}
				""";
		String ref = edit.substring(edit.lastIndexOf('/') + 1);
		String reviewed = actions.define("PlanReviewed", "EDIT", type, "", "selected", "");
		String reviewedId = reviewed.substring(reviewed.lastIndexOf('/') + 1);
		String path = ROOT + "/"
				+ call(ROOT + "/create", body.formatted(type, reviewedId, ref)).at("/summary/id").asString();
		call(path + "/publish", FIRST);
		order(create, "first");
		order(create, "second");
		var queue = context.getBean(AutomationQueueService.class);
		assertThat(queue.collect(10)).isEqualTo(2);
		var first = queue.claim().orElseThrow();
		var second = queue.claim().orElseThrow();
		var pending = java.util.concurrent.CompletableFuture.supplyAsync(() -> queue.admit(actor, first));
		var decision = queue.admit(actor, second);
		assertThat(pending.join().reason().isEmpty()).isNotEqualTo(decision.reason().isEmpty());
		db.execute("update ont_automation_run set ready_at=now() where status='RUNNING'");
		automation.dispatch();
		String requestId = db
			.fetchSingle("select effect_id from ont_automation_step where kind='ACTION' and status='PENDING'")
			.get(0, String.class);
		assertThat(count("select count(*) from ont_object_instance where properties->>'client' is not null")).isZero();
		login.accept("selected");
		http(context, "/api/automation/action-review/" + requestId + "/decide",
				"{\"approve\":true,\"comment\":\"审核通过\"}", 200);
		login.accept(actor.subject());
		assertThat(count("select count(*) from ont_object_instance where properties->>'client'='one'")).isOne();
		resume();
		assertThat(count("select count(*) from ont_object_instance where properties->>'client'='two'")).isOne();
	}

	/** 每次回拨保持规则内唯一性。 */
	private void shiftSlot() {
		db.execute(
				"""
						update ont_automation_run set position_no=position_no-100-attempts,event_version=event_version-100-attempts
						  where rule_id in (select id from ont_automation_rule where enabled)
						  and position_no>floor(extract(epoch from now())/60)-10
						""");
	}

	/** 模拟漏掉的多个计划点，只补最近一次。 */
	private void due() {
		db.execute(
				"update ont_automation_rule set cursor_no=floor(extract(epoch from now())/60)-8,next_poll_at=now() where enabled");
		automation.dispatch();
	}

	/** 在测试中推进待审批轮询时间。 */
	private void resume() {
		db.execute("update ont_automation_run set ready_at=now() where status='PENDING'");
		automation.dispatch();
	}

	/** 运行真实调度器，等待消费游标越过自动化自身产生的第二条事件。 */
	void verifyScheduledDelivery() {
		String type = ObjectLinkFixtures.type(context, "ScheduledOrder");
		String create = actions.define("ScheduledCreate", "CREATE", type, "", "", "");
		String body = """
				{"version":0,"definition":{"name":"生成跟进记录","description":"","triggerType":"OBJECT",
				"sourceId":"%s","eventKind":"CREATE","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				"functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,"actionId":"%s","actionVersion":1,
				"parameters":{"number":"child"},"notification":""}}
				""".formatted(type, create.substring(create.lastIndexOf('/') + 1));
		String path = ROOT + "/" + call(ROOT + "/create", body).at("/summary/id").asString();
		call(path + "/publish", FIRST);
		order(create, "parent");
		org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(15)).untilAsserted(() -> {
			assertThat(count("select cursor_no from ont_automation_rule")).isEqualTo(2);
			assertThat(count("select count(*) from ont_automation_run where status='SUCCEEDED'")).isOne();
		});
		assertThat(count("select count(*) from ont_automation_run")).isOne();
		assertThat(count("select count(*) from ont_object_instance")).isEqualTo(2);
	}

	/**
	 * @param actor 初始化后的规则负责人
	 */
	void verify(AuthenticatedIdentity actor) {
		String type = ObjectLinkFixtures.type(context, "AutoOrder");
		String create = actions.define("AutoCreate", "CREATE", type, "", "", "");
		String edit = actions.define("AutoEdit", "EDIT", type, "", "", "");
		String function = call("/api/logic/function/create", """
				{"version":0,"definition":{"code":"FormatOrder","name":"处理单号","description":"",
				"inputs":[{"name":"key","type":"STRING","description":""}],
				"blocks":[{"name":"formatted","operator":"UPPER","arguments":[{"kind":"REF","value":"key"}]}],
				"outputType":"STRING","tests":[ ]}}
				""").at("/summary/id").asString();
		call("/api/logic/function/" + function + "/publish", FIRST);
		String definition = """
				{"version":0,"definition":{"name":"订单自动化","description":"","triggerType":"OBJECT",
				 "sourceId":"%s","eventKind":"CREATE","matchMode":"ENTER","field":"number","operator":"NE","expected":"skip",
				 "functionId":"%s","functionRelease":1,"inputs":{"key":"$field.number"},"requireTrue":false,
				 "actionId":"%s","actionVersion":1,"parameters":{"client":"$result"},"notification":"订单已处理"}}
				"""
			.formatted(type, function, edit.substring(edit.lastIndexOf('/') + 1));
		String path = ROOT + "/" + call(ROOT + "/create", definition).at("/summary/id").asString();
		String baseline = order(create, "old");
		assertThat(call(path + "/preview", FIRST).get("result").asString()).isEqualTo("OLD");
		assertThat(client(baseline)).isNull();
		assertThat(count("select count(*) from sys_notification where kind='AUTOMATION'")).isZero();
		call(path + "/publish", FIRST);
		assertThat(call(ROOT + "/list?status=ACTIVE", null).get("total").asInt()).isOne();
		http(context, path + "/publish", FIRST, 409);
		String first = order(create, "abc");
		order(create, "skip");
		automation.dispatch();
		assertThat(client(first)).isEqualTo("ABC");
		verifyEventTrace(actor, first);
		assertThat(client(baseline)).isNull();
		assertThat(call(path + "/runs", null).get("total").asInt()).isEqualTo(2);
		assertThat(count("select count(*) from ont_automation_run where status='SKIPPED'")).isOne();
		assertThat(count("select count(*) from sys_notification where kind='AUTOMATION'")).isOne();
		db.execute("update ont_automation_rule set cursor_no=1,next_poll_at=now()");
		automation.dispatch();
		assertThat(count("select count(*) from ont_automation_run")).isEqualTo(2);
		String next = order(create, "def");
		verifyRecovery(path, next);
		var feed = context.getBean(ObjectEventFeed.class);
		long position = feed.head(actor, type);
		assertThat(feed.change(actor, type, position).fields()).containsEntry("client", "DEF");
		db.execute("""
				update ont_object_type set definition=jsonb_set(definition,'{properties,1,display}','"HIDDEN"')
				where id=cast(? as uuid)
				""", type);
		assertThat(feed.properties(actor, type)).doesNotContain("client");
		assertThat(feed.change(actor, type, position).fields()).doesNotContainKey("client");
		call(path + "/disable", "{\"version\":2}");
		String stopped = order(create, "stop");
		automation.dispatch();
		assertThat(client(stopped)).isNull();
		verifyDatasets(actor);
		verifyApproval(actor, definition, type, edit);
	}

	/** 核准触发动作、对象事件、异步领取、函数、下游动作均指向实际执行的同一条链路。 */
	private void verifyEventTrace(AuthenticatedIdentity actor, String order) {
		var source = db.fetchSingle("""
				select origin.trace_id, worker.id, worker.trace_id, q.action_request_id
				from ont_object_event e
				join ont_aip_execution_span origin on origin.id=e.source_span_id and origin.trace_id=e.source_trace_id
				    and origin.request_id=e.action_request_id::text and origin.kind='ACTION'
				join ont_automation_run q on q.event_id=e.instance_id and q.event_version=e.version
				    and q.source_span_id=e.source_span_id and q.source_trace_id=e.source_trace_id
				join ont_aip_execution_span worker on worker.parent_id=origin.id and worker.kind='AUTOMATION'
				    and worker.request_id=q.id::text
				where e.instance_id=? and e.kind='CREATE'
				""", UUID.fromString(order));
		assertThat(source.get(0, UUID.class)).isEqualTo(source.get(2, UUID.class));
		var children = db.fetch("""
				select kind,request_id from ont_aip_execution_span
				where trace_id=? and parent_id=? and elapsed_ms>=0 and error_code=''
				""", source.get(0, UUID.class), source.get(1, UUID.class));
		assertThat(children.getValues(0, String.class)).containsExactlyInAnyOrder("FUNCTION", "ACTION");
		assertThat(children.getValues(1, String.class)).contains(source.get(3, String.class));

		var history = context.getBean(ExecutionHistoryService.class);
		var traceId = source.get(0, String.class);
		var full = new EffectiveAuthorizationDTO(
				actor, Set.of(), Set.of("aip:observability:read", "object:type:read", "object:instance:read",
						"object:link:read", "object:action:read", "automation:rule:read", "logic:function:read"),
				Map.of(), Map.of());
		assertThat(history.trace(full, traceId).spans()).extracting(span -> span.kind())
			.containsExactlyInAnyOrder("ACTION", "AUTOMATION", "FUNCTION", "ACTION");
		var restricted = new EffectiveAuthorizationDTO(actor, Set.of(), Set.of("aip:observability:read",
				"object:type:read", "object:instance:read", "object:action:read", "automation:rule:read"), Map.of(),
				Map.of());
		assertThat(history.trace(restricted, traceId).spans()).singleElement().satisfies(span -> {
			assertThat(span.kind()).isEqualTo("AUTOMATION");
			assertThat(span.parentId()).isEmpty();
		});
	}

	/** 待审轮询不重复执行函数，审核人无法读取规则，停用后已在途的审核继续推进。 */
	private void verifyApproval(AuthenticatedIdentity actor, String original, String oldType, String oldEdit) {
		actions.prepareReviewer(actor);
		String type = ObjectLinkFixtures.type(context, "ReviewOrder");
		String create = actions.define("ReviewCreate", "CREATE", type, "", "", "");
		String edit = actions.define("ReviewEdit", "EDIT", type, "", "selected", "");
		String body = original.replace(oldType, type)
			.replace(oldEdit.substring(oldEdit.lastIndexOf('/') + 1), edit.substring(edit.lastIndexOf('/') + 1))
			.replace("订单自动化", "审核自动化");
		String path = ROOT + "/" + call(ROOT + "/create", body).at("/summary/id").asString();
		call(path + "/publish", FIRST);
		String order = order(create, "approved");
		automation.dispatch();
		JsonNode pending = call(path + "/runs", null).at("/items/0");
		assertThat(pending.get("status").asString()).isEqualTo("PENDING");
		long computations = count("select count(*) from ont_logic_run");
		db.execute("update ont_automation_run set ready_at=now() where status='PENDING'");
		automation.dispatch();
		assertThat(client(order)).isNull();
		assertThat(count("select count(*) from ont_logic_run")).isEqualTo(computations);
		call(path + "/disable", "{\"version\":2}");
		login.accept("selected");
		http(context, path + "/runs", null, 403);
		String requestId = db
			.fetchSingle("select action_request_id from ont_automation_run where id=?",
					UUID.fromString(pending.get("id").asString()))
			.get(0, String.class);
		assertThat(requestId).isNotEqualTo(pending.get("id").asString());
		http(context, "/api/automation/action-review/" + requestId + "/decide", "{\"approve\":true,\"comment\":\"同意\"}",
				200);
		login.accept(actor.subject());
		db.execute("update ont_automation_run set ready_at=now() where status='PENDING'");
		automation.dispatch();
		assertThat(client(order)).isEqualTo("APPROVED");
		assertThat(db.fetchSingle("""
				select count(*) from ont_action_run action
				join ont_aip_execution_span resumed on resumed.parent_id=action.source_span_id
				    and resumed.trace_id=action.source_trace_id and resumed.request_id=action.id::text
				join ont_object_event e on e.source_span_id=resumed.id and e.source_trace_id=resumed.trace_id
				where action.id=? and resumed.kind='ACTION' and resumed.error_code=''
				""", UUID.fromString(requestId)).get(0, Long.class)).isOne();
		assertThat(call(path + "/runs", null).at("/items/0/status").asString()).isEqualTo("SUCCEEDED");
		assertThat(count("select count(*) from ont_logic_run")).isEqualTo(computations);
	}

	/** 过期任务禁止旧线程继续提交，通知失败时只重试通知。 */
	private void verifyRecovery(String path, String next) {
		AutomationQueueService queue = context.getBean(AutomationQueueService.class);
		db.execute("update ont_automation_rule set next_poll_at=now()");
		assertThat(queue.collect(20)).isEqualTo(1);
		var lost = queue.claim().orElseThrow();
		db.execute("update ont_automation_run set ready_at=now() where status='RUNNING'");
		db.execute("alter table sys_notification add constraint fail_notice check (kind<>'AUTOMATION') not valid");
		try {
			automation.dispatch();
			assertThat(client(next)).isEqualTo("DEF");
			assertThat(queue.checkpoint(lost.lease(),
					new AutomationProgressDTO("SUCCEEDED", "过期", "NONE", "NONE", "NONE", 0, 0)))
				.isFalse();
			db.execute("update ont_automation_run set ready_at=now() where status='RETRY'");
			automation.dispatch();
			assertThat(call(path + "/runs?status=DEAD", null).get("total").asInt()).isOne();
		}
		finally {
			db.execute("alter table sys_notification drop constraint fail_notice");
		}
		String retry = path + "/runs/" + lost.lease().id() + "/retry";
		call(retry, "{}");
		http(context, retry, "{}", 409);
		automation.dispatch();
		assertThat(count("select count(*) from sys_notification where kind='AUTOMATION'")).isEqualTo(2);
		assertThat(count("select count(*) from ont_logic_run where caller='AUTOMATION'")).isEqualTo(3);
		assertThat(count("select count(*) from ont_automation_run where status='SUCCEEDED'")).isEqualTo(2);
		assertThat(count("select max(version) from ont_object_instance")).isEqualTo(2);
		var attempts = db.fetchSingle(
				"""
						select count(distinct trace_id),count(*) filter(where error_code<>''),count(*) filter(where error_code='')
						from ont_aip_execution_span where kind='AUTOMATION' and request_id=?
						""",
				lost.lease().id());
		assertThat(attempts.get(0, Long.class)).isOne();
		assertThat(attempts.get(1, Long.class)).isEqualTo(2);
		assertThat(attempts.get(2, Long.class)).isOne();
	}

	/** 两个数据集版本均为 2，切换来源后第二个事件仍应消费。 */
	private void verifyDatasets(AuthenticatedIdentity actor) {
		UUID first = dataset(actor), second = dataset(actor);
		String body = """
				{"version":0,"definition":{"name":"数据集发布","description":"","triggerType":"DATASET",
				 "sourceId":"%s","eventKind":"PUBLISH","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				 "functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,
				 "actionId":"","actionVersion":0,"parameters":{},"notification":"新版本"}}
				""";
		String path = ROOT + "/" + call(ROOT + "/create", body.formatted(first)).at("/summary/id").asString();
		call(path + "/publish", FIRST);
		publish(first);
		call(path + "/update", body.formatted(second).replace("\"version\":0", "\"version\":2"));
		call(path + "/publish", "{\"version\":3}");
		publish(second);
		automation.dispatch();
		assertThat(call(path + "/runs", null).get("total").asLong()).isEqualTo(2);
		assertThat(count("select count(*) from ont_automation_run where status='SUCCEEDED' and kind='PUBLISH'"))
			.isEqualTo(2);
	}

	/**
	 * @return 已发布首版的模拟数据集清单
	 */
	private UUID dataset(AuthenticatedIdentity actor) {
		UUID id = UUID.randomUUID();
		db.execute(
				"""
						with manifest as (
						insert into ont_dataset_manifest(id,issuer,subject,output_id,owner_name,name,category,grain,description,
						    current_version,latest_version)
						values(?,?,?,'out','owner','测试','','','',1,1) returning id)
						insert into ont_dataset_definition(manifest_id,revision,definition) select id,1,'{}'::jsonb from manifest
						""",
				id, actor.issuer(), actor.subject());
		return id;
	}

	/** 写入新修订号及其不可变定义，模拟数据集模块提交。 */
	private void publish(UUID id) {
		db.execute(
				"""
						with published as (
						update ont_dataset_manifest set current_version=2,latest_version=2 where id=? returning id)
						insert into ont_dataset_definition(manifest_id,revision,definition) select id,2,'{}'::jsonb from published
						""",
				id);
	}

	/**
	 * @return 动作创建的真实实例标识
	 */
	private String order(String create, String number) {
		return call(create + "/execute", actions.request("", 0, Map.of("number", number))).at("/result/objectId")
			.asString();
	}

	/**
	 * @return 自动化写入的客户属性
	 */
	private String client(String id) {
		return db.fetchSingle("select properties->>'client' from ont_object_instance where id=?", UUID.fromString(id))
			.get(0, String.class);
	}

	/**
	 * @return 隔离库统计
	 */
	private long count(String query) {
		return db.fetchSingle(query).get(0, Long.class);
	}

	/**
	 * @return 经过授权的 MVC 业务数据
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

}
