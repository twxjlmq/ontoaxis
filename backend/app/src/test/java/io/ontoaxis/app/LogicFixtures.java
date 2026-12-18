package io.ontoaxis.app;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.logic.service.impl.LogicCatalogService;
import org.jooq.DSLContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 通过 MVC 和隔离 PostgreSQL 验证函数管理、固定版本调用与运行历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class LogicFixtures {

	private static final String ROOT = "/api/logic/function";

	private static final JsonMapper JSON = new JsonMapper();

	private static final String DEFINITION = """
			{"code":"Price","name":"分摊金额","description":"金额除以份数",
			 "inputs":[{"name":"parts","type":"NUMBER","description":"份数"}],
			 "blocks":[{"name":"price","operator":"DIVIDE","arguments":[{"kind":"NUMBER","value":"20"},{"kind":"REF","value":"parts"}]}],
			 "outputType":"NUMBER","tests":[{"name":"两份","inputs":{"parts":"2"},"expected":"10"}]}
			""";

	private static final String EXECUTE = """
			{"release":1,"inputs":{"parts":"4"}}
			""";

	private final AssertableApplicationContext context;

	private final Consumer<String> login;

	/**
	 * @param context 测试应用
	 * @param login 切换已登录身份
	 */
	LogicFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
	}

	/**
	 * @param actor 管理员身份
	 */
	void verify(AuthenticatedIdentity actor) {
		String bad = DEFINITION.replace("\"10\"", "\"11\"");
		String id = call(ROOT + "/create", draft(0, bad)).at("/summary/id").asString();
		String path = ROOT + "/" + id;
		assertThat(call(ROOT + "/list?query=Price", null).get("total").asInt()).isOne();
		http(context, ROOT + "/create", draft(0, bad), 409);
		http(context, path + "/execute", EXECUTE, 404);
		assertThat(call(path + "/test", draft(1, bad)).at("/run/status").asString()).isEqualTo("FAILED");
		http(context, path + "/publish", "{\"version\":1}", 422);
		assertThat(call(path + "/test", draft(1, DEFINITION)).at("/assertions/0/passed").asBoolean()).isTrue();
		String preview = JSON.writeValueAsString(
				Map.of("version", 1, "definition", JSON.readTree(DEFINITION), "inputs", Map.of("parts", "4")));
		assertThat(call(path + "/preview", preview).at("/steps/0/value").asString()).isEqualTo("5");
		assertThat(call(path + "/detail", null).at("/definition/tests/0/expected").asString()).isEqualTo("11");
		assertThat(call(path + "/update", draft(1, DEFINITION)).at("/summary/version").asLong()).isEqualTo(2);
		http(context, path + "/preview", preview, 409);
		verifyPublicationRollback(actor, id);
		publishConcurrently(actor, id);
		assertThat(call(path + "/execute", EXECUTE).get("value").asString()).isEqualTo("5");
		http(context, path + "/execute", EXECUTE.replace("\"4\"", "\"0\""), 422);
		http(context, path + "/execute", EXECUTE.replace("\"4\"", "\"secret-value\""), 422);
		http(context, path + "/execute", EXECUTE.replace("\"inputs\"", "\"caller\":\"ACTION\",\"inputs\""), 400);
		http(context, path + "/delete", "{\"version\":3}", 409);
		http(context, path + "/publish", "{\"version\":3}", 409);
		String updated = DEFINITION.replace("\"20\"", "\"40\"").replace("\"10\"", "\"20\"");
		http(context, path + "/update", draft(3, updated.replace("Price", "Renamed")), 409);
		call(path + "/update", draft(3, updated));
		assertThat(call(path + "/publish", "{\"version\":4}").at("/summary/release").asLong()).isEqualTo(2);
		assertThat(call(path + "/detail?release=1", null).at("/definition/tests/0/expected").asString())
			.isEqualTo("10");
		assertThat(call(path + "/execute", EXECUTE.replace(":1", ":2")).get("value").asString()).isEqualTo("10");
		FunctionRegistry registry = context.getBean(FunctionRegistry.class);
		for (LogicCaller caller : List.of(LogicCaller.ACTION, LogicCaller.WORKSHOP, LogicCaller.AUTOMATION)) {
			assertThat(registry.execute(actor, id, 1, Map.of("parts", "4"), caller).value()).isEqualTo("5");
		}
		String history = http(context, path + "/runs", null, 200);
		assertThat(history)
			.contains("FAILED", "TEST", "EXECUTE", "PREVIEW", "ACTION", "WORKSHOP", "AUTOMATION", "第 1 个计算块", "除数不能为零")
			.doesNotContain("secret-value", "parts");
		assertThat(call(path + "/runs?page=1&pageSize=1", null).get("total").asLong()).isEqualTo(10);
		DSLContext db = context.getBean(DSLContext.class);
		assertThat(db.fetch("""
				select operation from sys_change_audit_log
				where resource_type='LOGIC_FUNCTION' and resource_id=? and actor_subject=?
				""", id, actor.subject()).getValues(0, String.class)).containsExactlyInAnyOrder("CREATE", "UPDATE",
				"PUBLISH", "UPDATE", "PUBLISH");
		assertThat(db.fetchSingle("select count(*) from ont_logic_run where policy_version like 'owner-v1-%'")
			.get(0, Long.class)).isEqualTo(10);
		assertThat(db.fetchSingle("select count(*) from ont_object_instance").get(0, Long.class)).isZero();
		String discarded = ROOT + "/"
				+ call(ROOT + "/create", draft(0, DEFINITION.replace("Price", "Temp"))).at("/summary/id").asString();
		http(context, discarded + "/delete", "{\"version\":1}", 200);
		http(context, discarded + "/detail", null, 404);
		verifyAccess(actor, id, path, registry);
	}

	/**
	 * 强制快照写入失败，工作版本、发布序号及发布审计必须与事务一起回滚。
	 * @param actor 函数负责人
	 * @param id 函数标识
	 */
	private void verifyPublicationRollback(AuthenticatedIdentity actor, String id) {
		DSLContext db = context.getBean(DSLContext.class);
		LogicCatalogService catalog = context.getBean(LogicCatalogService.class);
		db.execute("alter table ont_logic_release add constraint reject_snapshot check (false) not valid");
		try {
			assertThatThrownBy(() -> catalog.publish(actor, id, 2)).hasMessageContaining("reject_snapshot");
		}
		finally {
			db.execute("alter table ont_logic_release drop constraint reject_snapshot");
		}
		var summary = catalog.current(actor, id, 2).summary();
		assertThat(summary.release()).isZero();
		assertThat(summary.changed()).isTrue();
	}

	/**
	 * @param actor 函数负责人
	 * @param id 函数标识
	 */
	private void publishConcurrently(AuthenticatedIdentity actor, String id) {
		LogicCatalogService catalog = context.getBean(LogicCatalogService.class);
		CyclicBarrier start = new CyclicBarrier(2);
		Callable<Integer> task = () -> {
			start.await(10, TimeUnit.SECONDS);
			try {
				catalog.publish(actor, id, 2);
				return 200;
			}
			catch (BusinessException failure) {
				return failure.status();
			}
		};
		try (var pool = Executors.newFixedThreadPool(2)) {
			var first = pool.submit(task);
			var second = pool.submit(task);
			assertThat(List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)))
				.containsExactlyInAnyOrder(200, 409);
		}
		catch (Exception failure) {
			throw new AssertionError("并发发布异常", failure);
		}
	}

	/**
	 * @param actor 函数负责人
	 * @param id 函数标识
	 * @param path 函数路径
	 * @param registry 内部调用入口
	 */
	private void verifyAccess(AuthenticatedIdentity actor, String id, String path, FunctionRegistry registry) {
		var other = new AuthenticatedIdentity(actor.issuer(), "selected", "selected");
		context.getBean(IdentityDirectoryService.class).syncVerifiedIdentity(other);
		var role = context.getBean(RoleManagementService.class)
			.createRole("logic_reader", "函数用户", true, BusinessWriteFixtures.metadata());
		var permissions = context.getBean(RolePermissionService.class);
		permissions.grantRolePermissions(role.id(), List.of("logic:function:read"), BusinessWriteFixtures.metadata());
		context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(other.subject()), BusinessWriteFixtures.metadata());
		assertThatThrownBy(() -> registry.execute(other, id, 1, Map.of("parts", "4"), LogicCaller.ACTION))
			.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
		login.accept(other.subject());
		http(context, path + "/execute", EXECUTE, 403);
		assertThat(call(ROOT + "/list", null).get("total").asInt()).isZero();
		http(context, path + "/runs", null, 404);
		http(context, path + "/detail?release=1", null, 404);
		login.accept(actor.subject());
		permissions.grantRolePermissions(role.id(), List.of("logic:function:execute"),
				BusinessWriteFixtures.metadata());
		login.accept(other.subject());
		http(context, path + "/execute", EXECUTE, 404);
		login.accept(actor.subject());
		assertThatThrownBy(() -> registry.execute(other, id, 1, Map.of("parts", "4"), LogicCaller.ACTION))
			.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(404));
		permissions.revokeRolePermissions(role.id(), List.of("logic:function:execute"),
				BusinessWriteFixtures.metadata());
		assertThatThrownBy(() -> registry.execute(other, id, 1, Map.of("parts", "4"), LogicCaller.ACTION))
			.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
	}

	/**
	 * @param version 草稿版本
	 * @param definition 定义正文
	 * @return 写请求
	 */
	private String draft(long version, String definition) {
		return JSON.writeValueAsString(Map.of("version", version, "definition", JSON.readTree(definition)));
	}

	/**
	 * @param path API 路径
	 * @param body 空值发送 GET
	 * @return 成功响应中的业务数据
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

}
