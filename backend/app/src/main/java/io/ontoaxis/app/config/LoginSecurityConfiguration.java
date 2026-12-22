package io.ontoaxis.app.config;

import io.ontoaxis.mcp.config.McpRequestFilter;

import java.io.IOException;
import java.util.Optional;

import jakarta.servlet.http.HttpServletResponse;

import io.ontoaxis.access.security.AuthorizationValidatingSuccessHandler;
import io.ontoaxis.access.security.ExternalAuthentication;
import io.ontoaxis.access.security.ExternalAuthenticationManager;
import io.ontoaxis.core.IdentityAdmissionService;
import io.ontoaxis.core.audit.SessionAudit;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.IdentityInitializationService;
import io.ontoaxis.core.security.identity.IdentityMappingService;
import io.ontoaxis.web.AdmittedOidcUserService;
import io.ontoaxis.web.IdentityAdmissionFilter;
import io.ontoaxis.web.config.LoginRedirectProperties;
import io.ontoaxis.web.security.login.OidcLoginDiagnostics;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;

/**
 * 装配本应用的OAuth2登录与安全策略，决定URL边界、安全链顺序及会话/CSRF行为。
 *
 * <p>
 * {@link AdmittedOidcUserService} 完成登录准入，{@link IdentityAdmissionFilter} 逐请求复检。 外部
 * JWT/PAT 走独立的无状态安全链，MCP 仅在明确启用后开放。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LoginRedirectProperties.class)
public class LoginSecurityConfiguration {

	private static final SafeLogger logger = SafeLogger.getLogger(LoginSecurityConfiguration.class);

	/**
	 * 为本应用登录链注册唯一诊断实例，不注册额外Servlet过滤器。
	 * @return 只观察标准会话授权请求仓库的诊断组件
	 */
	@Bean
	OidcLoginDiagnostics oidcLoginDiagnostics() {
		return new OidcLoginDiagnostics();
	}

	/**
	 * 外部只读接口仅接受受限 Bearer 身份，其他路径默认拒绝。
	 * @param externalAuthenticationManager 外部凭据验证器
	 * @param mcpEnabled 与 MCP 服务共用的开关
	 * @param http 安全配置
	 * @return 无状态外部安全链
	 * @throws Exception 安全配置失败
	 */
	@Bean
	@Order(1)
	SecurityFilterChain externalFilterChain(HttpSecurity http,
			ExternalAuthenticationManager externalAuthenticationManager,
			@Value("${spring.ai.mcp.server.enabled:false}") boolean mcpEnabled) throws Exception {
		AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
			response.setHeader("WWW-Authenticate", "Bearer");
			writeError(response, 401, "UNAUTHENTICATED");
		};
		http.securityMatcher("/api/integration/**", "/mcp", "/mcp/**")
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
			.requestCache(cache -> cache.requestCache(new NullRequestCache()))
			.csrf(csrf -> csrf.disable())
			.oauth2ResourceServer(resource -> resource
				.authenticationManagerResolver(request -> externalAuthenticationManager)
				.authenticationEntryPoint(unauthorized)
				.accessDeniedHandler((request, response, exception) -> writeError(response, 403, "ACCESS_DENIED")))
			.addFilterBefore(
					new McpRequestFilter(mcpEnabled,
							(request, response, error) -> writeError(response, 403, error.getMessage())),
					AuthorizationFilter.class)
			.authorizeHttpRequests(
					authorize -> authorize.requestMatchers(HttpMethod.POST, "/mcp")
						.access((auth, context) -> new AuthorizationDecision(mcpEnabled
								&& McpRequestFilter.endpoint(context.getRequest())
								&& auth.get() instanceof ExternalAuthentication external && external.isAuthenticated()))
						.requestMatchers(HttpMethod.GET, "/api/integration/dictionary/{id}/options",
								"/api/integration/operation-type/options")
						.access((auth, context) -> new AuthorizationDecision(
								auth.get() instanceof ExternalAuthentication external && external.isAuthenticated()))
						.anyRequest()
						.denyAll())
			.exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized)
				.accessDeniedHandler((request, response, exception) -> writeError(response, 403, "ACCESS_DENIED")));
		return http.build();
	}

	/**
	 * 使用固定可信目标建立登录成功处理器，不读取请求目标参数。
	 * @param loginRedirectProperties 登录返回地址配置
	 * @return 始终跳转到配置目标的成功处理器
	 */
	@Bean
	SimpleUrlAuthenticationSuccessHandler loginAuthenticationSuccessHandler(
			LoginRedirectProperties loginRedirectProperties) {
		SimpleUrlAuthenticationSuccessHandler handler = new SimpleUrlAuthenticationSuccessHandler(
				loginRedirectProperties.successUrl());
		handler.setAlwaysUseDefaultTargetUrl(true);
		return handler;
	}

	/**
	 * 建立浏览器登录链，仅开放已实现的登录落地入口和会话接口。
	 * @param http 安全配置
	 * @param clientRegistrationRepository 受信任的服务端 OIDC client
	 * @param identityAdmissionService access 实现的准入规则
	 * @param identityInitializationService 显式开启的可信身份初始化扩展
	 * @param identityMappingService 已验证身份的最小展示映射
	 * @param authorizationDataProvider 登录成功时校验的业务授权来源
	 * @param loginRedirectProperties 固定前端返回地址
	 * @param oidcLoginDiagnostics 授权请求及登录结果的安全诊断
	 * @param loginAuthenticationSuccessHandler 使用固定返回地址的登录成功处理器
	 * @param applicationEventPublisher 会话结果审计发布器
	 * @param maxAuthenticationAgeSeconds OIDC 身份在本地会话中的最长使用时间
	 * @return 浏览器安全链
	 * @throws Exception 安全配置失败
	 */
	@Bean
	@Order(2)
	SecurityFilterChain browserFilterChain(HttpSecurity http, ClientRegistrationRepository clientRegistrationRepository,
			IdentityAdmissionService identityAdmissionService,
			Optional<IdentityInitializationService> identityInitializationService,
			Optional<IdentityMappingService> identityMappingService,
			AuthorizationDataProvider authorizationDataProvider, LoginRedirectProperties loginRedirectProperties,
			OidcLoginDiagnostics oidcLoginDiagnostics,
			SimpleUrlAuthenticationSuccessHandler loginAuthenticationSuccessHandler,
			ApplicationEventPublisher applicationEventPublisher,
			@Value("${ontoaxis.identity.max-authentication-age-seconds:1800}") long maxAuthenticationAgeSeconds)
			throws Exception {

		DefaultOAuth2AuthorizationRequestResolver resolver = new DefaultOAuth2AuthorizationRequestResolver(
				clientRegistrationRepository, "/oauth2/authorization");
		resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
		OidcClientInitiatedLogoutSuccessHandler logoutHandler = new OidcClientInitiatedLogoutSuccessHandler(
				clientRegistrationRepository);
		// 固定返回配置的可信应用地址，不从请求 Host 推导外部退出目标。
		logoutHandler.setPostLogoutRedirectUri(clientRegistrationRepository.findByRegistrationId("keycloak")
			.getRedirectUri()
			.replace("/login/oauth2/code/keycloak", "/"));
		http.requestCache(cache -> cache.requestCache(new NullRequestCache()))
			.authorizeHttpRequests(authorize -> authorize
				.requestMatchers("/", "/api/session/csrf", "/api/session/handoff/exchange",
						"/oauth2/authorization/keycloak", "/login/oauth2/code/keycloak")
				.permitAll()
				.requestMatchers("/api/session/current", "/api/session/handoff", "/api/access/**", "/api/system/**",
						"/api/dataconnection/**", "/api/pipeline/**", "/api/dataset/**", "/api/object/**",
						"/api/automation/**", "/api/logic/**", "/api/workshop/**", "/api/wiki/**", "/api/aip/**",
						"/api/lineage/**", "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui.html",
						"/swagger-ui/**")
				.authenticated()
				.anyRequest()
				.denyAll())
			.oauth2Login(login -> login
				.authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver)
					.authorizationRequestRepository(oidcLoginDiagnostics))
				.authorizedClientRepository(new HttpSessionOAuth2AuthorizedClientRepository())
				.userInfoEndpoint(info -> info.oidcUserService(new AdmittedOidcUserService(identityAdmissionService,
						identityInitializationService, identityMappingService)))
				.successHandler(new AuthorizationValidatingSuccessHandler(authorizationDataProvider,
						(request, response, authentication) -> {
							SessionAudit.LOGIN_SUCCESS.publish(applicationEventPublisher, authentication);
							oidcLoginDiagnostics.logAuthenticationSuccess(request);
							loginAuthenticationSuccessHandler.onAuthenticationSuccess(request, response,
									authentication);
						}, loginRedirectProperties.successUrl() + "?loginError=authentication_failed",
						applicationEventPublisher))
				.failureHandler((request, response, exception) -> {
					SessionAudit.LOGIN_FAILURE.publish(applicationEventPublisher, null);
					oidcLoginDiagnostics.logAuthenticationFailure(request, exception);
					if (request.getSession(false) != null) {
						request.getSession(false).invalidate();
					}
					response.sendRedirect(loginRedirectProperties.successUrl() + "?loginError=authentication_failed");
				}))
			.logout(logout -> logout
				.addLogoutHandler((request, response, authentication) -> SessionAudit.LOGOUT
					.publish(applicationEventPublisher, authentication))
				.logoutSuccessHandler(logoutHandler))
			.exceptionHandling(LoginSecurityConfiguration::configureApiErrors)
			.addFilterBefore(new IdentityAdmissionFilter(identityAdmissionService, maxAuthenticationAgeSeconds,
					applicationEventPublisher), AuthorizationFilter.class);
		return http.build();
	}

	/**
	 * 两条安全链统一返回会话失效和权限拒绝响应。
	 * @param errors 当前安全链的异常处理配置
	 */
	private static void configureApiErrors(ExceptionHandlingConfigurer<HttpSecurity> errors) {
		errors.authenticationEntryPoint((request, response, exception) -> writeError(response, 401, "UNAUTHENTICATED"))
			.accessDeniedHandler((request, response, exception) -> writeError(response, 403, "ACCESS_DENIED"));
	}

	/**
	 * 返回无敏感细节的认证错误。
	 * @param response HTTP 响应
	 * @param status HTTP 状态
	 * @param code 稳定错误编码
	 * @throws IOException 写入失败
	 */
	static void writeError(HttpServletResponse response, int status, String code) throws IOException {
		response.setStatus(status);
		response.setContentType("application/json;charset=UTF-8");
		response.setHeader("Cache-Control", "no-store");
		logger.debug("认证请求被拒绝 status={} businessCode={}", status, code);
		String message = status == 401 ? "请先登录或重新登录。" : "当前请求未获授权或安全校验未通过。";
		response.getWriter().write("{\"code\":" + status + ",\"msg\":\"" + message + "\"}");
	}

}
