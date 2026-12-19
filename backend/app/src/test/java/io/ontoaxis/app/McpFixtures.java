package io.ontoaxis.app;

import io.ontoaxis.mcp.McpToolCatalog;

import io.ontoaxis.access.security.ExternalAuthenticationManager;
import io.ontoaxis.access.service.CredentialService;
import java.util.List;
import io.ontoaxis.access.security.ExternalAuthentication;
import io.ontoaxis.access.security.CredentialScopes;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.authorization.MachineRoleProvider;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import io.ontoaxis.mcp.config.McpConfiguration;
import io.ontoaxis.mcp.integration.McpCallerAccess;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerStatelessAutoConfiguration;
import org.springframework.ai.mcp.server.webmvc.autoconfigure.McpServerStatelessWebMvcAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用临时 PostgreSQL 上的真实令牌和 MVC 协议入口验证目录裁剪和受控调用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class McpFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private McpFixtures() {
	}

	/** 仅向本次测试授权对象读取。 */
	static void verify(AssertableApplicationContext context) {
		String type = ObjectLinkFixtures.type(context, "McpOrder");
		String hidden = ObjectLinkFixtures.type(context, "McpOrderHidden");
		var db = context.getBean(org.jooq.DSLContext.class);
		db.execute(
				"update ont_object_type set definition=jsonb_set(definition,'{visibility}',to_jsonb('HIDDEN'::text)) where id=?",
				java.util.UUID.fromString(hidden));
		db.execute(
				"update ont_object_type set definition=jsonb_set(definition,'{properties,1,display}',to_jsonb('HIDDEN'::text)) where id=?",
				java.util.UUID.fromString(type));
		ObjectLinkFixtures.instance(db, type, "A0001", "restricted-client");
		http(context, "/api/access/personal-token/create", """
				{"name":"未完整委派","scopes":["mcp:action:execute"]}
				""", 422);
		String response = http(context, "/api/access/personal-token/create", """
				{"name":"只读对象","scopes":["object:type:read","object:instance:read"]}
				""", 200);
		String token = JSON.readTree(response).at("/data/token").asString();
		var manager = context.getBean(ExternalAuthenticationManager.class);
		var credential = manager.authenticate(new BearerTokenAuthenticationToken(token));
		var catalog = context.getBean(McpToolCatalog.class);
		var access = new McpCallerAccess(context.getBean(CredentialService.class),
				context.getBean(AuthorizationService.class), catalog,
				context.getBean(io.ontoaxis.mcp.McpMachineScope.class));
		new WebApplicationContextRunner()
			.withPropertyValues("spring.ai.mcp.server.enabled=true", "spring.ai.mcp.server.type=SYNC",
					"spring.ai.mcp.server.protocol=STATELESS")
			.withConfiguration(AutoConfigurations.of(McpServerStatelessWebMvcAutoConfiguration.class,
					McpServerStatelessAutoConfiguration.class))
			.withUserConfiguration(Web.class, McpConfiguration.class)
			.withBean("mcpServerJsonMapper", JsonMapper.class, () -> JSON)
			.withBean(McpCallerAccess.class, () -> access)
			.withBean(McpToolCatalog.class, () -> catalog)
			.run(server -> {
				assertThat(server).hasNotFailed();
				var mvc = MockMvcBuilders.webAppContextSetup(server).build();
				var original = SecurityContextHolder.getContext().getAuthentication();
				SecurityContextHolder.getContext().setAuthentication(credential);
				try {
					var init = rpc(mvc, "initialize",
							"""
									{"protocolVersion":"2025-11-25","capabilities":{},"clientInfo":{"name":"fixture","version":"1"}}
									""");
					assertThat(init.at("/serverInfo/name").asString()).isNotEmpty();
					var listed = rpc(mvc, "tools/list", "{}").path("tools");
					assertThat(listed.size()).isEqualTo(5);
					assertThat(listed.toString()).contains("list_object_types", "describe_object_type", "query_objects")
						.doesNotContain("query_links", "run_function", "read_knowledge", "preview_action");
					var types = data(mvc, """
							{"name":"list_object_types","arguments":{"query":"mcporder"}}
							""");
					assertThat(types.path("total").asInt()).isOne();
					assertThat(types.at("/items/0/id").asString()).isEqualTo(type);
					assertThat(types.toString()).doesNotContain("owner", "audit", "description", hidden);
					var properties = data(mvc, """
							{"name":"describe_object_type","arguments":{"typeId":"%s"}}
							""".formatted(type));
					assertThat(properties.path("total").asInt()).isOne();
					assertThat(properties.at("/items/0/code").asString()).isEqualTo("number");
					assertThat(properties.toString()).doesNotContain("client", "source", "defaultValue",
							"referenceTypeId");
					assertThat(rpc(mvc, "tools/call", """
							{"name":"describe_object_type","arguments":{"typeId":"%s"}}
							""".formatted(hidden)).path("isError").asBoolean()).isTrue();
					var result = rpc(mvc, "tools/call", """
							{"name":"query_objects","arguments":{"typeId":"%s"}}
							""".formatted(type));
					assertThat(result.path("isError").asBoolean()).isFalse();
					assertThat(JSON.readTree(result.at("/content/0/text").asString()).path("total").asInt()).isOne();
					assertThat(db.fetchSingle(
							"select count(*) from ont_mcp_call where credential_id=? and tool='query_objects' and status='SUCCESS'",
							((ExternalAuthentication) credential).credential().id())
						.get(0, Integer.class)).isPositive();
					assertThat(result.toString()).contains("A0001").doesNotContain("restricted-client");
					assertThat(data(mvc, """
							{"name":"query_objects","arguments":{"typeId":"%s","query":"restricted-client"}}
							""".formatted(type)).path("total").asInt()).isZero();
					assertThat(rpc(mvc, "tools/call", """
							{"name":"query_links","arguments":{"typeId":"%s","objectId":"%s"}}
							""".formatted(type, type)).path("isError").asBoolean()).isTrue();
				}
				finally {
					SecurityContextHolder.getContext().setAuthentication(original);
				}
				machine(context, mvc, type);
				requestAction(context, mvc, manager);
			});
	}

	/** 用协议入口验证动作工具可发现、强制幂等键且不能从工具请求自批。 */
	private static void requestAction(AssertableApplicationContext context, MockMvc mvc,
			ExternalAuthenticationManager manager) throws Exception {
		var actions = new ActionFixtures(context, ignored -> {
		});
		var type = ObjectLinkFixtures.type(context, "McpSdkOrder");
		var path = actions.define("McpSdkCreate", "CREATE", type, "", "", "");
		var id = path.substring(path.lastIndexOf('/') + 1);
		var permissions = context.getBean(McpToolCatalog.class).required("execute_action");
		var body = JSON.writeValueAsString(java.util.Map.of("name", "动作委派", "scopes", permissions));
		var token = JSON.readTree(http(context, "/api/access/personal-token/create", body, 200))
			.at("/data/token")
			.asString();
		var grant = manager.authenticate(new BearerTokenAuthenticationToken(token));
		var previous = SecurityContextHolder.getContext().getAuthentication();
		try {
			SecurityContextHolder.getContext().setAuthentication(grant);
			assertThat(rpc(mvc, "tools/list", "{}").path("tools").toString()).contains("execute_action",
					"preview_action", "describe_action_type");
			var params = """
					{"name":"execute_action","arguments":{"requestId":"%s","actionId":"%s","version":1,"values":{"number":"SDK"}}}
					"""
				.formatted(java.util.UUID.randomUUID(), id);
			assertThat(rpc(mvc, "tools/call", params.replace("\"version\":1", "\"confirmed\":true,\"version\":1"))
				.path("isError")
				.asBoolean()).isTrue();
			var pending = data(mvc, params);
			assertThat(pending.path("status").asString()).isEqualTo("WAITING_CONFIRMATION");
			assertThat(data(mvc, params)).isEqualTo(pending);
			assertThat(context.getBean(org.jooq.DSLContext.class)
				.fetchSingle("select count(*) from ont_action_run")
				.get(0, Integer.class)).isZero();
		}
		finally {
			SecurityContextHolder.getContext().setAuthentication(previous);
		}
	}

	/** 用真实授权、凭据与对象策略验证机器调用。此处只替代 JWT 验签，签发者校验由 ExternalAuthenticationTest 覆盖。 */
	private static void machine(AssertableApplicationContext context, MockMvc mvc, String forbidden) throws Exception {
		var role = context.getBean(RoleManagementService.class)
			.createRole("mcprobot", "智能体", true, BusinessWriteFixtures.metadata());
		context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(), List.of("object:type:read", "object:instance:read"),
					BusinessWriteFixtures.metadata());
		var account = context.getBean(AuthorizationService.class).currentAuthorization().identity();
		String base = "/api/access/machine-application";
		http(context, base + "/create",
				"""
						{"name":"销售助手","clientId":"sync","ownerSubject":"selected","purpose":"查询订单","roleId":"%s","scopes":["object:type:read","object:instance:read"]}
						"""
					.formatted(role.id()),
				200);
		var credentials = context.getBean(CredentialService.class);
		var first = credentials.findMachine(account.issuer(), "sync");
		var path = base + "/" + first.id() + "/mcp";
		assertThat(http(context, path, null, 200)).contains("query_objects").doesNotContain("execute_action");
		String type = ObjectLinkFixtures.type(context, "MachineOrders");
		var db = context.getBean(org.jooq.DSLContext.class);
		String id = ObjectLinkFixtures.instance(db, type, "A", "13812345678");
		ObjectLinkFixtures.instance(db, type, "B", "13987654321");
		http(context, "/api/object/security/" + type + "/save",
				"""
						{"version":0,"typeVersion":1,"enabled":true,
						"masks":[{"property":"client","kind":"PHONE","symbol":"*","prefix":0,"suffix":0}],
						"rules":[{"name":"合作方","subjectKind":"APPLICATION","subject":"sync","subjectName":"销售助手","match":"ALL",
						"groups":[{"match":"ALL","conditions":[{"property":"number","operator":"EQ","source":"CONSTANT","values":["A"]}]}],
						"plain":["number"],"masked":["client"]}]}
						""",
				200);
		var command = """
				{"version":0,"tools":["list_object_types","query_objects","get_object"],"resources":["OBJECT:%s"]}
				""".formatted(type);
		http(context, path + "/save", command.replace("get_object", "execute_action"), 422);
		http(context, path + "/save", command, 200);
		http(context, path + "/save", command, 409);
		var credential = credentials.findMachine(account.issuer(), "sync");
		var actor = new AuthenticatedIdentity(account.issuer(), credential.subject(), "sync");
		var grants = context.getBean(MachineRoleProvider.class).loadMachineAuthorization(actor, role.id());
		var auth = mock(ExternalAuthentication.class);
		when(auth.authorization()).thenReturn(CredentialScopes.restrict(grants, credential.scopes()));
		when(auth.credential()).thenReturn(credential);
		when(auth.getPrincipal()).thenReturn(actor);
		when(auth.isAuthenticated()).thenReturn(true);
		var original = SecurityContextHolder.getContext().getAuthentication();
		var query = """
				{"name":"query_objects","arguments":{"typeId":"%s"}}
				""";
		try {
			SecurityContextHolder.getContext().setAuthentication(auth);
			assertThat(rpc(mvc, "tools/list", "{}").path("tools").size()).isEqualTo(3);
			var catalog = data(mvc, """
					{"name":"list_object_types","arguments":{}}
					""");
			assertThat(catalog.path("total").asInt()).isOne();
			var rows = data(mvc, query.formatted(type));
			assertThat(rows.path("total").asInt()).isOne();
			assertThat(rows.toString()).contains("138****5678").doesNotContain("13812345678", "13987654321");
			assertThat(data(mvc, """
					{"name":"get_object","arguments":{"typeId":"%s","objectId":"%s"}}
					""".formatted(type, id)).toString()).contains("138****5678").doesNotContain("13812345678");
			assertThat(rpc(mvc, "tools/call", query.formatted(forbidden)).path("isError").asBoolean()).isTrue();
		}
		finally {
			SecurityContextHolder.getContext().setAuthentication(original);
		}
		assertThat(http(context, path, null, 200)).contains("SUCCESS", "DENIED").doesNotContain("13812345678");
		http(context, path + "/save", """
				{"version":1,"tools":[],"resources":[]}
				""", 200);
		try {
			SecurityContextHolder.getContext().setAuthentication(auth);
			assertThat(rpc(mvc, "tools/call", query.formatted(type)).path("isError").asBoolean()).isTrue();
		}
		finally {
			SecurityContextHolder.getContext().setAuthentication(original);
		}
	}

	/** 解析成功的工具响应，失败结果不得当作空目录。 */
	private static JsonNode data(MockMvc mvc, String params) throws Exception {
		var result = rpc(mvc, "tools/call", params);
		assertThat(result.path("isError").asBoolean()).isFalse();
		return JSON.readTree(result.at("/content/0/text").asString());
	}

	/** 执行一次 MCP JSON-RPC 调用并核验协议结果。 */
	private static JsonNode rpc(MockMvc mvc, String method, String params) throws Exception {
		String request = """
				{"jsonrpc":"2.0","id":1,"method":"%s","params":%s}
				""".formatted(method, params);
		var raw = mvc
			.perform(post("/mcp").accept("application/json", "text/event-stream")
				.contentType("application/json")
				.content(request))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsByteArray();
		var message = JSON.readTree(raw);
		assertThat(message.has("error")).as(message.toString()).isFalse();
		return message.get("result");
	}

	/** 使用真实 WebMVC 函数式路由。 */
	@Configuration(proxyBeanMethods = false)
	@EnableWebMvc
	static class Web {

	}

}
