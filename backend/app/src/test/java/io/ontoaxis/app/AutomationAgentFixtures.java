package io.ontoaxis.app;

import java.util.concurrent.CompletableFuture;
import io.ontoaxis.automation.service.AutomationService;
import org.jooq.DSLContext;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import tools.jackson.databind.json.JsonMapper;
import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 使用隔离数据库和本地测试模型模拟无请求上下文的定时触发。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AutomationAgentFixtures {

	/**
	 * 测试工具只提供静态入口。
	 */
	private AutomationAgentFixtures() {
	}

	/**
	 * @param context 真实应用装配
	 * @param path 已将第二版启用为只读函数的助手
	 */
	static void verify(AssertableApplicationContext context, String path) {
		var json = new JsonMapper();
		var db = context.getBean(DSLContext.class);
		String root = "/api/automation/rule";
		String draft = """
				{"version":0,"definition":{"name":"跟进订单","description":"","triggerType":"TIME","sourceId":"",
				"eventKind":"TIME","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
				"functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,"actionId":"","actionVersion":0,
				"parameters":{},"notification":"","cooldownSeconds":0,
				"schedule":{"frequency":"INTERVAL","minutes":30,"time":"09:00","weekday":1,"zone":"Asia/Shanghai",
				"missed":"LATEST","thresholdOperator":"GTE","threshold":1},"steps":[
				{"key":"chat","name":"订单助手","kind":"AGENT","refId":"%s","version":2,"agentConfirmed":true,
				"bindings":{"question":"查询订单","var.编号":"$time"},"requireTrue":false,"text":"","reviewers":[],"condition":"","expected":""},
				{"key":"notice","name":"提醒","kind":"NOTIFY","refId":"","version":0,"bindings":{},"requireTrue":false,
				"text":"请跟进订单","reviewers":[],"condition":"chat","expected":"模拟回答"}]}}
				"""
			.formatted(path.substring(path.lastIndexOf('/') + 1));
		String id = json.readTree(http(context, root + "/create", draft, 200)).at("/data/summary/id").asString();
		String rule = root + "/" + id;
		long before = db.fetchCount(org.jooq.impl.DSL.table("ont_aip_agent_run"));
		assertThat(http(context, rule + "/preview", "{\"version\":1}", 200)).contains("不外发");
		assertThat(db.fetchCount(org.jooq.impl.DSL.table("ont_aip_agent_run"))).isEqualTo((int) before);
		http(context, rule + "/publish", "{\"version\":1}", 200);
		http(context, path + "/delete", "{\"version\":3}", 409);
		db.execute("update ont_automation_rule set cursor_no=cursor_no-60,next_poll_at=now() where id=?::uuid", id);
		var service = context.getBean(AutomationService.class);
		// 先让助手完成、通知失败，确保下一次领取必须从已完成的助手步骤恢复。
		db.execute(
				"alter table sys_notification add constraint fail_agent_notice check (kind<>'AUTOMATION') not valid");
		try {
			CompletableFuture.runAsync(service::dispatch).join();
		}
		finally {
			db.execute("alter table sys_notification drop constraint fail_agent_notice");
		}
		var first = json.readTree(http(context, rule + "/runs", null, 200)).at("/data/items/0");
		assertThat(first.get("status").asString()).isEqualTo("RETRY");
		assertThat(first.get("functionStatus").asString()).isEqualTo("SUCCEEDED");
		assertThat(first.get("notificationStatus").asString()).isEqualTo("FAILED");
		String runId = first.get("id").asString();
		String configure = path + "/function/configure";
		http(context, configure, "{\"release\":2,\"enabled\":false}", 200);
		db.execute("update ont_automation_run set ready_at=now() where id=?::uuid", runId);
		CompletableFuture.runAsync(service::dispatch).join();
		var blocked = json.readTree(http(context, rule + "/runs", null, 200)).at("/data/items/0");
		assertThat(blocked.get("status").asString()).isIn("RETRY", "DEAD");
		assertThat(blocked.get("message").asString()).contains("AGENT_FUNCTION_DISABLED");
		assertThat(blocked.toString()).doesNotContain("模拟回答");
		http(context, configure, "{\"release\":2,\"enabled\":true}", 200);
		if ("DEAD".equals(blocked.get("status").asString()))
			http(context, rule + "/runs/" + runId + "/retry", "{}", 200);
		else
			db.execute("update ont_automation_run set ready_at=now() where id=?::uuid", runId);
		CompletableFuture.runAsync(service::dispatch).join();
		var runs = json.readTree(http(context, rule + "/runs", null, 200)).get("data");
		assertThat(runs.get("total").asLong()).isOne();
		assertThat(runs.at("/items/0/status").asString()).isEqualTo("SUCCEEDED");
		assertThat(runs.at("/items/0/notificationStatus").asString()).isEqualTo("SENT");
		assertThat(db.fetchCount(org.jooq.impl.DSL.table("ont_aip_agent_run"))).isEqualTo((int) before + 1);
		verifyTrace(db, runId);
		assertThat(db.fetchCount(org.jooq.impl.DSL.table("ont_automation_step"),
				org.jooq.impl.DSL.condition("run_id=?::uuid and output_value is not null", runId)))
			.isZero();
		http(context, rule + "/disable", "{\"version\":2}", 200);
	}

	/** 定时任务重试时恢复原链路，跳过已完成的助手，保留首次真实模型调用。 */
	private static void verifyTrace(DSLContext db, String runId) {
		var attempts = db.fetchSingle("""
				select count(*),count(distinct trace_id),count(*) filter(where error_code='')
				from ont_aip_execution_span where kind='AUTOMATION' and request_id=?
				""", runId);
		assertThat(attempts.get(0, Long.class)).isEqualTo(3);
		assertThat(attempts.get(1, Long.class)).isOne();
		assertThat(attempts.get(2, Long.class)).isOne();
		var nested = db.fetchSingle("""
				select count(distinct a.id),count(distinct m.id)
				from ont_aip_execution_span w
				join ont_aip_execution_span a on a.parent_id=w.id and a.trace_id=w.trace_id and a.kind='AGENT'
				left join ont_aip_execution_span m on m.parent_id=a.id and m.trace_id=w.trace_id and m.kind='MODEL'
				where w.kind='AUTOMATION' and w.request_id=?
				""", runId);
		assertThat(nested.get(0, Long.class)).isOne();
		assertThat(nested.get(1, Long.class)).isPositive();
	}

}
