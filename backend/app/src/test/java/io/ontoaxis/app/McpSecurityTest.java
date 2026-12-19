package io.ontoaxis.app;

import io.ontoaxis.mcp.McpToolCatalog;

import java.util.Map;
import java.util.List;
import io.ontoaxis.mcp.McpTool;
import io.ontoaxis.mcp.McpMachineScope;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyLong;
import java.util.Set;

import jakarta.servlet.Filter;

import io.ontoaxis.access.security.CredentialScopes;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.access.service.impl.DefaultAuthorizationService;
import io.ontoaxis.mcp.integration.McpCallerAccess;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 在真实外部过滤链之后接入同步探针，验证 MCP 身份、委派范围及请求体边界。 协议握手和工具执行由独立的 SDK 集成用例验证。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = LoginSecurityTest.TestConfiguration.class)
@TestPropertySource(properties = "spring.ai.mcp.server.enabled=true")
class McpSecurityTest {

	private static final String BEARER = "Bearer " + LoginSecurityTest.PERSONAL;

	private static final String ALLOWED = "query_objects";

	private final CredentialService credentials = mock(CredentialService.class);

	private final AuthorizationDataProvider users = mock(AuthorizationDataProvider.class);

	private final McpCallerAccess access = new McpCallerAccess(credentials,
			new DefaultAuthorizationService(users, mock(CurrentIdentityProvider.class)),
			new McpToolCatalog(List.of(() -> List.of(
					new McpTool(ALLOWED, "查询对象", Map.of(), List.of(),
							Set.of("object:type:read", "object:instance:read"), List.of(),
							(actor, args, resources) -> actor.subject()),
					new McpTool("query_links", "查询关联", Map.of(), List.of(), Set.of("object:link:read"), List.of(),
							(actor, args, resources) -> actor.subject())))),
			mock(McpMachineScope.class));

	@Autowired
	private WebApplicationContext context;

	private MockMvc mvc;

	@BeforeEach
	void setup() {
		this.mvc = MockMvcBuilders.webAppContextSetup(this.context).apply(springSecurity()).build();
	}

	@Test
	void delegatesOnceAndKeepsBodyAndScope() throws Exception {
		Filter probe = (request, response, chain) -> {
			assertThat(this.access.visible(ALLOWED)).isTrue();
			assertThat(this.access.visible("unknown")).isFalse();
			String forbidden = "query_links";
			assertThat(this.access.visible(forbidden)).isFalse();
			assertThatThrownBy(() -> this.access.invoke(forbidden, java.util.Map.of()))
				.isInstanceOf(BusinessException.class);
			var current = RequestContextHolder.getRequestAttributes();
			try {
				RequestContextHolder.resetRequestAttributes();
				assertThat(this.access.visible(ALLOWED)).isFalse();
				assertThatThrownBy(() -> this.access.invoke(ALLOWED, java.util.Map.of()))
					.isInstanceOf(BusinessException.class);
			}
			finally {
				RequestContextHolder.setRequestAttributes(current);
			}
			verify(this.credentials).recordMcpCall(any(), any(), eq(forbidden), eq("DENIED"), anyLong());
			assertThatThrownBy(() -> this.access.invoke(ALLOWED, Map.of("unexpected", "value")))
				.isInstanceOf(BusinessException.class);
			verify(this.credentials).recordMcpCall(any(), any(), eq(ALLOWED), eq("FAILED"), anyLong());
			assertThat(this.access.invoke(ALLOWED, java.util.Map.of()))
				.isEqualTo("\"user\"".getBytes(java.nio.charset.StandardCharsets.UTF_8));
			response.getWriter().write(request.getReader().readLine());
		};
		var security = this.context.getBean("springSecurityFilterChain", Filter.class);
		var secured = MockMvcBuilders.webAppContextSetup(this.context).addFilters(security, probe).build();
		String body = "{\"jsonrpc\":\"2.0\"}";
		var result = secured
			.perform(post("/mcp").header("Authorization", BEARER)
				.contentType("application/json;charset=UTF-8")
				.content(body))
			.andExpect(status().isOk())
			.andExpect(content().string(body))
			.andReturn();
		assertThat(result.getRequest().getSession(false)).isNull();
		verify(this.credentials, org.mockito.Mockito.times(2)).recordUse(any(), any());
		verify(this.credentials).recordMcpCall(any(), any(), eq(ALLOWED), eq("SUCCESS"), anyLong());
		verifyNoInteractions(this.users);
	}

	@Test
	void rejectsBrowserOriginAndUnpublishedRoutes() throws Exception {
		this.mvc.perform(post("/mcp").with(oidcLogin())).andExpect(status().isForbidden());
		this.mvc.perform(post("/mcp").param("access_token", LoginSecurityTest.PERSONAL))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string("WWW-Authenticate", "Bearer"));
		this.mvc.perform(post("/mcp").header("Authorization", BEARER).header("Origin", "https://example.invalid"))
			.andExpect(status().isForbidden());
		this.mvc.perform(get("/mcp").header("Authorization", BEARER).header("Origin", "null"))
			.andExpect(status().isForbidden());
		this.mvc.perform(get("/mcp").header("Authorization", BEARER))
			.andExpect(status().isMethodNotAllowed())
			.andExpect(header().string("Allow", "POST"));
		this.mvc.perform(post("/mcp/tools").header("Authorization", BEARER)).andExpect(status().isForbidden());
		verifyNoInteractions(this.credentials);
	}

	@Test
	void limitsJsonBodyBeforeSdkDispatch() throws Exception {
		this.mvc.perform(
				post("/mcp").header("Authorization", BEARER).contentType("application/json").content(new byte[65537]))
			.andExpect(status().is(413));
		this.mvc
			.perform(post("/mcp").header("Authorization", BEARER)
				.contentType("application/json")
				.header("Content-Encoding", "gzip")
				.content("{}"))
			.andExpect(status().isUnsupportedMediaType());
		this.mvc.perform(post("/mcp").header("Authorization", BEARER).contentType("text/plain").content("{}"))
			.andExpect(status().isUnsupportedMediaType());
		verifyNoInteractions(this.credentials);
	}

	@Test
	void restrictsMcpScopesToEffectiveDelegatedPermissions() {
		var actor = new AuthenticatedIdentity("issuer", "person", "某人");
		var permissions = Set.of("object:type:read", "object:instance:read", "object:link:read", "logic:function:read",
				"logic:function:execute", "object:action:read", "object:action:execute", "wiki:article:read");
		var grant = new EffectiveAuthorizationDTO(actor, Set.of("admin"), permissions, Map.of(), Map.of());
		assertThat(CredentialScopes.options(permissions)).hasSize(8)
			.containsEntry("object:action:execute", "预检动作（不执行）");
		assertThat(CredentialScopes.machineCodes()).contains("object:instance:read")
			.doesNotContain("object:action:execute");
		assertThatThrownBy(() -> CredentialScopes.encodeMachine(Set.of("object:action:execute"), permissions))
			.isInstanceOf(BusinessException.class);
		var restricted = CredentialScopes.restrict(grant, Set.of("object:type:read", "system:dictionary:read"));
		assertThat(restricted.permissions()).containsExactly("object:type:read");
		assertThat(restricted.roles()).isEmpty();
		assertThatThrownBy(() -> CredentialScopes.encode(Set.of("object:instance:update"), permissions))
			.isInstanceOf(BusinessException.class);
	}

}
