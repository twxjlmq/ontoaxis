package io.ontoaxis.access.security;

import java.io.IOException;
import java.util.Objects;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import io.ontoaxis.platform.security.context.AuthorizationContextInitializer;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 在每个认证请求开始重建授权执行上下文，结束时无条件释放线程状态。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class AuthorizationContextFilter extends OncePerRequestFilter {

	private final AuthorizationContextInitializer authorizationContextInitializer;

	/**
	 * 创建请求执行上下文过滤器。
	 * @param authorizationContextInitializer 必需的授权上下文初始化器
	 */
	public AuthorizationContextFilter(AuthorizationContextInitializer authorizationContextInitializer) {
		this.authorizationContextInitializer = Objects.requireNonNull(authorizationContextInitializer);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		try {
			var authentication = SecurityContextHolder.getContext().getAuthentication();
			if (authentication != null && authentication.isAuthenticated()
					&& authentication.getPrincipal() instanceof OidcUser user) {
				try {
					this.authorizationContextInitializer.initialize(AuthenticatedIdentity.fromOidcUser(user));
				}
				catch (RuntimeException exception) {
					response.setStatus(503);
					response.setHeader("Cache-Control", "no-store");
					response.setContentType("application/json;charset=UTF-8");
					response.getWriter().write("{\"code\":503,\"msg\":\"授权上下文暂不可用，请稍后重试。\"}");
					return;
				}
			}
			chain.doFilter(request, response);
		}
		finally {
			this.authorizationContextInitializer.clear();
		}
	}

}
