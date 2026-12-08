package io.ontoaxis.access.security;

import java.io.IOException;
import java.util.Objects;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import io.ontoaxis.platform.security.context.AuthorizationContextInitializer;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

/**
 * 登录认证后初始化应用授权，失败时撤销已保存认证会话并返回受控登录错误。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class AuthorizationInitializingSuccessHandler implements AuthenticationSuccessHandler {

	private static final Logger logger = LoggerFactory.getLogger(AuthorizationInitializingSuccessHandler.class);

	private final AuthorizationContextInitializer authorizationContextInitializer;

	private final AuthenticationSuccessHandler authenticationSuccessHandler;

	private final String failureUrl;

	/**
	 * 创建认证后授权初始化处理器。
	 * @param authorizationContextInitializer 必需的授权初始化器
	 * @param authenticationSuccessHandler 初始化成功后的认证响应处理器
	 * @param failureUrl 固定可信登录失败地址
	 */
	public AuthorizationInitializingSuccessHandler(AuthorizationContextInitializer authorizationContextInitializer,
			AuthenticationSuccessHandler authenticationSuccessHandler, String failureUrl) {
		this.authorizationContextInitializer = Objects.requireNonNull(authorizationContextInitializer);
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
			this.authorizationContextInitializer.initialize(AuthenticatedIdentity.fromOidcUser(user));
		}
		catch (RuntimeException exception) {
			logger.warn("登录授权初始化失败，分类={}", exception.getClass().getSimpleName());
			SecurityContextHolder.clearContext();
			if (request.getSession(false) != null) {
				request.getSession(false).invalidate();
			}
			response.sendRedirect(this.failureUrl);
			return;
		}
		finally {
			this.authorizationContextInitializer.clear();
		}
		this.authenticationSuccessHandler.onAuthenticationSuccess(request, response, authentication);
	}

}
