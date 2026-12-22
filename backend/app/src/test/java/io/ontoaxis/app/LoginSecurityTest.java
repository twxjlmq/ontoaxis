package io.ontoaxis.app;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.access.IdentityAdmissionProperties;
import io.ontoaxis.access.controller.SessionController;
import io.ontoaxis.access.controller.SessionHandoffController;
import io.ontoaxis.access.dto.CredentialIdentityDTO;
import io.ontoaxis.access.security.ExternalAuthenticationManager;
import io.ontoaxis.access.security.PersonalToken;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.access.service.impl.DefaultIdentityAdmissionService;
import io.ontoaxis.app.config.LoginSecurityConfiguration;
import io.ontoaxis.basic.config.BasicConfiguration;
import io.ontoaxis.basic.controller.IntegrationOptionController;
import io.ontoaxis.basic.service.RoleService;
import io.ontoaxis.core.IdentityAdmissionService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.authorization.MachineRoleProvider;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.web.controller.CsrfController;
import io.ontoaxis.web.security.session.SessionHandoffService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 验证浏览器准入、CSRF、授权入口和外部链的失败关闭行为。
 *
 * <p>
 * 使用框架 OIDC 测试身份验证请求链；不将它当作真实签名或身份平台验证。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@org.springframework.test.context.event.RecordApplicationEvents
@ExtendWith({ SpringExtension.class, OutputCaptureExtension.class })
@WebAppConfiguration
@ContextConfiguration(classes = LoginSecurityTest.TestConfiguration.class)
class LoginSecurityTest {

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;

	static final String PERSONAL = PersonalToken.generate();

	@Autowired
	private org.springframework.test.context.event.ApplicationEvents applicationEvents;

	/** 初始化完整安全过滤链而非直接调用 Controller。 */
	@BeforeEach
	void initializeSecurityChain() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).apply(springSecurity()).build();
	}

	/** 文档与UI均须登录，不能因引入文档依赖而匿名暴露。 */
	@Test
	void protectsDocumentationEndpoints() throws Exception {
		for (String path : List.of("/v3/api-docs", "/v3/api-docs/session", "/swagger-ui.html",
				"/swagger-ui/index.html")) {
			this.mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
		}
	}

	/** 未登录 API 返回 JSON 401，不跳转到外部身份页。 */
	@Test
	void rejectsAnonymousCurrentUserRequest() throws Exception {
		this.mockMvc.perform(get("/api/session/current"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value(401))
			.andExpect(jsonPath("$.msg").isString());
	}

	/** 仅合法稳定身份可获取最小展示信息。 */
	@Test
	void returnsAdmittedCurrentUserWithoutTokens() throws Exception {
		this.mockMvc
			.perform(get("/api/session/current").with(oidcLogin().idToken(token -> token.issuedAt(Instant.now())
				.issuer("https://idp.invalid")
				.subject("allowed")
				.claim("preferred_username", "ontoaxis")
				.claim("name", "本枢用户"))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.subject").value("allowed"))
			.andExpect(jsonPath("$.data.username").value("ontoaxis"))
			.andExpect(jsonPath("$.data.accessToken").doesNotExist())
			.andExpect(header().string("Cache-Control", containsString("no-store")));
		org.mockito.Mockito.verifyNoInteractions(this.webApplicationContext
			.getBean(io.ontoaxis.core.security.authorization.AuthorizationDataProvider.class));
	}

	/** 白名单不匹配时，即使 OIDC 已认证也拒绝应用访问。 */
	@Test
	void rejectsAuthenticatedUnapprovedSubject() throws Exception {
		this.mockMvc
			.perform(get("/api/session/current").with(oidcLogin()
				.idToken(token -> token.issuedAt(Instant.now()).issuer("https://idp.invalid").subject("denied"))))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value(403));
	}

	/** 同名主体来自不同签发者时仍须拒绝，可信 issuer 仅来自 OAuth2 注册信息。 */
	@Test
	void rejectsAllowedSubjectFromDifferentIssuer() throws Exception {
		this.mockMvc
			.perform(get("/api/session/current").with(oidcLogin().idToken(
					token -> token.issuedAt(Instant.now()).issuer("https://untrusted.invalid").subject("allowed"))))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value(403));
	}

	/** CSRF 初始化触发实际 token 生成且不能缓存。 */
	@Test
	void initializesCsrfForAnonymousBrowser() throws Exception {
		this.mockMvc.perform(get("/api/session/csrf"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.token").isString())
			.andExpect(jsonPath("$.data.headerName").value("X-CSRF-TOKEN"))
			.andExpect(header().string("Cache-Control", containsString("no-store")));
	}

	/** 缺失 CSRF 的退出请求不能注销会话。 */
	@Test
	void rejectsLogoutWithoutCsrf() throws Exception {
		this.mockMvc.perform(post("/logout")).andExpect(status().isForbidden());
	}

	/** 未实现的外部路径不能凭浏览器 OIDC 会话得到访问权。 */
	@Test
	void deniesExternalApiEvenWithBrowserIdentity() throws Exception {
		this.mockMvc.perform(get("/api/integration/probe").with(oidcLogin())).andExpect(status().isForbidden());
		this.mockMvc.perform(get("/api/integration/operation-type/options").with(oidcLogin()))
			.andExpect(status().isForbidden());
		this.mockMvc.perform(get("/api/integration/operation-type/options").param("access_token", "ignored"))
			.andExpect(status().isUnauthorized());
		this.mockMvc.perform(get("/api/access/personal-token/list").header("Authorization", "Bearer example"))
			.andExpect(status().isUnauthorized());
		this.mockMvc.perform(get("/mcp")).andExpect(status().isUnauthorized());
		this.mockMvc
			.perform(post("/mcp").header("Authorization", "Bearer " + PERSONAL)
				.contentType("application/json")
				.content("{}"))
			.andExpect(status().isForbidden());
	}

	/** 验证 Bearer 解析、无状态读取和无隐式身份回退。 */
	@Test
	void acceptsOnlyExplicitBearerOnIntegrationRoutes() throws Exception {
		String path = "/api/integration/operation-type/options";
		var result = this.mockMvc.perform(get(path).header("Authorization", "Bearer " + PERSONAL))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", containsString("no-store")))
			.andReturn();
		assertThat(result.getRequest().getSession(false)).isNull();
		assertThat(result.getResponse().getContentAsString()).doesNotContain(PERSONAL);
		this.mockMvc.perform(get(path).with(oidcLogin()).header("Authorization", "Bearer oax_pat_invalid"))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string("WWW-Authenticate", "Bearer"));
		this.mockMvc.perform(get("/api/integration/unpublished").header("Authorization", "Bearer " + PERSONAL))
			.andExpect(status().isForbidden());
		this.mockMvc.perform(post(path).header("Authorization", "Bearer " + PERSONAL))
			.andExpect(status().isForbidden());
	}

	/** 登录入口只跳转授权端点，并包含 PKCE S256 而不包含 secret。 */
	@Test
	void startsAuthorizationCodeFlowWithPkce() throws Exception {
		this.mockMvc.perform(get("/oauth2/authorization/keycloak"))
			.andExpect(status().is3xxRedirection())
			.andExpect(header().string("Location", containsString("code_challenge_method=S256")))
			.andExpect(header().string("Location", containsString("state=")))
			.andExpect(header().string("Location", not(containsString("client-secret"))));
	}

	/** 绝对认证时长过期时拒绝继续使用会话，不靠请求活动无限续期。 */
	@Test
	void rejectsStaleAuthenticatedSession() throws Exception {
		this.mockMvc.perform(get("/api/session/current")
			.with(oidcLogin().idToken(token -> token.issuedAt(Instant.now().minusSeconds(3600))
				.issuer("https://idp.invalid")
				.subject("allowed"))))
			.andExpect(status().isUnauthorized());
	}

	/** 任何未声明业务接口保持拒绝。 */
	@Test
	void deniesUnknownBusinessEndpoint() throws Exception {
		this.mockMvc.perform(get("/api/system/users")).andExpect(status().isUnauthorized());
	}

	/** 已登录会话可签发一次性交接令牌，新标签页凭令牌确认身份并可建立独立会话。 */
	@Test
	void issuesAndExchangesSessionHandoffTokenOnce() throws Exception {
		var issued = this.mockMvc
			.perform(post("/api/session/handoff").with(oidcLogin().idToken(token -> token.issuedAt(Instant.now())
				.issuer("https://idp.invalid")
				.subject("allowed")
				.claim("preferred_username", "ontoaxis"))).with(csrf()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.token").isString())
			.andExpect(jsonPath("$.data.expiresInSeconds").value(60))
			.andExpect(header().string("Cache-Control", containsString("no-store")))
			.andReturn();
		String token = new tools.jackson.databind.json.JsonMapper().readTree(issued.getResponse().getContentAsString())
			.at("/data/token")
			.asString();
		var exchanged = this.mockMvc
			.perform(post("/api/session/handoff/exchange").with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"" + token + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.subject").value("allowed"))
			.andExpect(jsonPath("$.data.username").value("ontoaxis"))
			.andExpect(header().string("Cache-Control", containsString("no-store")))
			.andReturn();
		MockHttpSession session = (MockHttpSession) exchanged.getRequest().getSession(false);
		assertThat(session).isNotNull();
		assertThat(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNotNull();
		this.mockMvc.perform(get("/api/session/current").session(session))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.subject").value("allowed"));
		this.mockMvc
			.perform(post("/api/session/handoff/exchange").with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"" + token + "\"}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value(401));
	}

	/** 匿名会话不能签发交接令牌；无效令牌不建立会话。 */
	@Test
	void rejectsUnauthenticatedIssueAndInvalidHandoffToken() throws Exception {
		this.mockMvc.perform(post("/api/session/handoff").with(csrf())).andExpect(status().isUnauthorized());
		this.mockMvc
			.perform(post("/api/session/handoff/exchange").with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"invalid-token\"}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value(401));
		this.mockMvc.perform(post("/api/session/handoff").with(oidcLogin())).andExpect(status().isForbidden());
	}

	/**
	 * 验证诊断仓库实际接入安全链，未知回调记录原因并保持拒绝及固定跳转。
	 * @param output 当前测试捕获的日志
	 */
	@Test
	void logsAuthorizationAndMissingCallbackContext(CapturedOutput output) throws Exception {
		this.mockMvc.perform(get("/oauth2/authorization/keycloak")).andExpect(status().is3xxRedirection());
		this.mockMvc
			.perform(get("/login/oauth2/code/keycloak").param("code", "secret-authorization-code")
				.param("state", "secret-callback-state"))
			.andExpect(status().is3xxRedirection())
			.andExpect(header().string("Location", "/?loginError=authentication_failed"));
		assertThat(this.applicationEvents.stream(io.ontoaxis.core.dto.ChangeAuditLogDTO.class)).singleElement()
			.satisfies(event -> {
				assertThat(event.operation()).isEqualTo("LOGIN_FAILURE");
				assertThat(event.actor()).isNull();
				assertThat(event.toString()).doesNotContain("secret-authorization-code", "secret-callback-state");
			});
		assertThat(output.getOut())
			.contains("OIDC 登录发起", "OIDC 登录回调", "OIDC 登录失败", "lookupResult=SESSION_MISSING",
					"errorCode=authorization_request_not_found", "requestedSessionPresent=false")
			.doesNotContain("secret-authorization-code", "secret-callback-state", "test-only-not-a-real-secret");
	}

	/**
	 * 不匹配回调记录诊断后仍销毁原会话，不能为了排查而放宽认证。
	 * @param output 当前测试捕获的日志
	 */
	@Test
	void invalidatesMismatchedLoginSessionAfterDiagnostic(CapturedOutput output) throws Exception {
		var result = this.mockMvc.perform(get("/oauth2/authorization/keycloak"))
			.andExpect(status().is3xxRedirection())
			.andReturn();
		var session = (MockHttpSession) result.getRequest().getSession(false);
		this.mockMvc
			.perform(get("/login/oauth2/code/keycloak").session(session)
				.param("code", "secret-code")
				.param("state", "secret-wrong-state"))
			.andExpect(status().is3xxRedirection())
			.andExpect(header().string("Location", "/?loginError=authentication_failed"));
		assertThat(session.isInvalid()).isTrue();
		assertThat(output.getOut()).contains("lookupResult=STATE_MISMATCH")
			.doesNotContain("secret-code", "secret-wrong-state");
	}

	/**
	 * 只为安全链测试提供离线 client 和确定的身份规则。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@Configuration(proxyBeanMethods = false)
	@EnableWebMvc
	@EnableWebSecurity
	@Import({ io.ontoaxis.web.config.CapabilityConfiguration.class, BasicConfiguration.class,
			LoginSecurityConfiguration.class, SessionController.class, CsrfController.class,
			io.ontoaxis.web.controller.ApiExceptionHandler.class, SessionHandoffController.class,
			SessionHandoffService.class })
	static class TestConfiguration {

		/**
		 * @return 安全链测试不访问真实身份目录。
		 */
		@Bean
		io.ontoaxis.core.security.identity.IdentityPlatformDirectory identityPlatformDirectory() {
			return org.mockito.Mockito.mock(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class);
		}

		@Bean
		@org.springframework.context.annotation.Primary
		io.ontoaxis.core.security.authorization.AuthorizationDataProvider authorizationDataProvider() {
			return org.mockito.Mockito.mock(io.ontoaxis.core.security.authorization.AuthorizationDataProvider.class);
		}

		/** 使用隔离凭据目录，避免依赖开发库。 */
		@Bean
		ExternalAuthenticationManager externalAuthenticationManager(ClientRegistrationRepository registrations) {
			var directory = org.mockito.Mockito.mock(IdentityPlatformDirectory.class);
			var service = org.mockito.Mockito.mock(CredentialService.class);
			String issuer = "https://idp.invalid";
			var scope = Set.of("system:operation-type:read", "object:type:read", "object:instance:read");
			var time = OffsetDateTime.now();
			org.mockito.Mockito.when(service.findToken(PersonalToken.digest(PERSONAL)))
				.thenReturn(new CredentialIdentityDTO("one", issuer, "user", null, null, scope, time, time.plusDays(7),
						0, Set.of(), Set.of()));
			org.mockito.Mockito.when(directory.issuer()).thenReturn(issuer);
			org.mockito.Mockito.when(directory.getUser("user"))
				.thenReturn(new DirectoryUser("user", "user", "用户", true));
			return new ExternalAuthenticationManager(service, directory,
					org.mockito.Mockito.mock(RoleAdmissionLookup.class),
					identity -> new EffectiveAuthorizationDTO(identity, Set.of("reader"), scope, Map.of(), Map.of()),
					org.mockito.Mockito.mock(MachineRoleProvider.class), registrations, "ontoaxis-api");
		}

		/** 仅测试过滤链，业务方法权限在数据库集成用例中验证。 */
		@Bean
		IntegrationOptionController integrationOptionController() {
			return new IntegrationOptionController(
					org.mockito.Mockito.mock(io.ontoaxis.basic.service.DictionaryService.class),
					org.mockito.Mockito.mock(io.ontoaxis.basic.service.OperationTypeService.class));
		}

		/** 创建无网络发现的 client，避免测试依赖外部环境。 */
		@Bean
		ClientRegistrationRepository clientRegistrationRepository() {
			ClientRegistration clientRegistration = ClientRegistration.withRegistrationId("keycloak")
				.clientId("test-client")
				.clientSecret("test-only-not-a-real-secret")
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("http://localhost:8080/login/oauth2/code/keycloak")
				.scope("openid", "profile")
				.authorizationUri("https://idp.invalid/auth")
				.tokenUri("https://idp.invalid/token")
				.jwkSetUri("https://idp.invalid/certs")
				.issuerUri("https://idp.invalid")
				.providerConfigurationMetadata(Map.of("end_session_endpoint", "https://idp.invalid/logout"))
				.build();
			return new InMemoryClientRegistrationRepository(clientRegistration);
		}

		/** 创建不授予业务权限的初始身份准入规则。 */
		@Bean
		IdentityAdmissionService identityAdmissionService(ClientRegistrationRepository clientRegistrationRepository,
				RoleService roleService) {
			return new DefaultIdentityAdmissionService(new IdentityAdmissionProperties(Set.of("allowed")),
					clientRegistrationRepository, roleService);
		}

	}

}
