package io.ontoaxis.app;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.access.IdentityAdmissionProperties;
import io.ontoaxis.access.controller.SessionController;
import io.ontoaxis.access.service.impl.DefaultIdentityAdmissionService;
import io.ontoaxis.app.config.LoginSecurityConfiguration;
import io.ontoaxis.basic.config.BasicConfiguration;
import io.ontoaxis.basic.service.RoleService;
import io.ontoaxis.core.IdentityAdmissionService;
import io.ontoaxis.web.controller.CsrfController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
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
		this.mockMvc.perform(get("/mcp")).andExpect(status().isUnauthorized());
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
			LoginSecurityConfiguration.class, SessionController.class, CsrfController.class })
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
