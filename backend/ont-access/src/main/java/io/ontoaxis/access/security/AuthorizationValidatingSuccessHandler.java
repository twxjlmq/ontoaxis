package io.ontoaxis.access.security;

import java.io.IOException;
import java.util.Objects;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import io.ontoaxis.core.audit.SessionAudit;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

/**
 * 登录认证后检查应用授权是否可读取，失败时撤销已保存认证会话并返回受控登录错误。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class AuthorizationValidatingSuccessHandler implements AuthenticationSuccessHandler {

	private static final Logger logger = LoggerFactory.getLogger(AuthorizationValidatingSuccessHandler.class);

	private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

	private final AuthorizationDataProvider authorizationDataProvider;

	private final AuthenticationSuccessHandler authenticationSuccessHandler;

	private final String failureUrl;

	private final ApplicationEventPublisher applicationEventPublisher;

	/**
	 * 建立登录成功后的应用授权校验。
	 * @param authorizationDataProvider 系统授权配置数据来源
	 * @param authenticationSuccessHandler 授权检查成功后的认证响应处理器
	 * @param applicationEventPublisher 会话审计发布器
	 * @param failureUrl 固定可信登录失败地址
	 */
	public AuthorizationValidatingSuccessHandler(AuthorizationDataProvider authorizationDataProvider,
			AuthenticationSuccessHandler authenticationSuccessHandler, String failureUrl,
			ApplicationEventPublisher applicationEventPublisher) {
		this.applicationEventPublisher = applicationEventPublisher;
		this.authorizationDataProvider = Objects.requireNonNull(authorizationDataProvider);
		this.authenticationSuccessHandler = authenticationSuccessHandler;
		this.failureUrl = failureUrl;
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException, ServletException {
		try {
			if (!(authentication.getPrincipal() instanceof OidcUser user)) {
				throw new IllegalStateException("无效登录身份");
			}
			this.authorizationDataProvider.loadAuthorization(AuthenticatedIdentity.fromOidcUser(user));
		}
		catch (RuntimeException exception) {
			logger.warn("登录授权读取失败，分类={}", exception.getClass().getSimpleName());
			SessionAudit.AUTHORIZATION_FAILURE.publish(this.applicationEventPublisher, authentication);
			this.logoutHandler.logout(request, response, authentication);
			response.sendRedirect(this.failureUrl);
			return;
		}
		this.authenticationSuccessHandler.onAuthenticationSuccess(request, response, authentication);
	}

}
