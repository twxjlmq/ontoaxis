package io.ontoaxis.web;

import java.io.IOException;
import java.time.Instant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import io.ontoaxis.core.IdentityAdmissionService;
import io.ontoaxis.core.audit.SessionAudit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 对会话中的身份逐次重检本地准入，避免仅在登录时验证。
 *
 * <p>
 * 准入失败清理会话与安全上下文；未来资源授权仍须由业务服务独立校验。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class IdentityAdmissionFilter extends OncePerRequestFilter {

	private static final Logger logger = LoggerFactory.getLogger(IdentityAdmissionFilter.class);

	private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

	private final IdentityAdmissionService identityAdmissionService;

	private final long maxAuthenticationAgeSeconds;

	private final ApplicationEventPublisher applicationEventPublisher;

	/**
	 * 创建请求门禁。
	 * @param identityAdmissionService 当前身份准入规则
	 * @param applicationEventPublisher 会话审计发布器
	 * @param maxAuthenticationAgeSeconds 本地会话允许距最近 OIDC 认证的最大秒数
	 */
	public IdentityAdmissionFilter(IdentityAdmissionService identityAdmissionService, long maxAuthenticationAgeSeconds,
			ApplicationEventPublisher applicationEventPublisher) {
		this.applicationEventPublisher = applicationEventPublisher;
		this.identityAdmissionService = identityAdmissionService;
		if (maxAuthenticationAgeSeconds <= 0) {
			throw new IllegalArgumentException("认证最大时长必须大于零");
		}
		this.maxAuthenticationAgeSeconds = maxAuthenticationAgeSeconds;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {

		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof OidcUser oidcUser) {
			if (oidcUser.getIssuedAt() == null
					|| !oidcUser.getIssuedAt().plusSeconds(this.maxAuthenticationAgeSeconds).isAfter(Instant.now())) {
				rejectSession(request, response, authentication, HttpServletResponse.SC_UNAUTHORIZED,
						SessionAudit.AUTHENTICATION_EXPIRED);
				return;
			}
			if (!this.identityAdmissionService.isAdmitted(oidcUser.getIssuer().toString(), oidcUser.getSubject())) {
				rejectSession(request, response, authentication, HttpServletResponse.SC_FORBIDDEN,
						SessionAudit.IDENTITY_NOT_ADMITTED);
				return;
			}
		}
		filterChain.doFilter(request, response);
		if (response.getStatus() == HttpServletResponse.SC_FORBIDDEN)
			SessionAudit.ACCESS_DENIED.publish(this.applicationEventPublisher, authentication);
	}

	/**
	 * 清理无效会话并返回不包含身份秘密的错误。
	 * @param request 当前请求
	 * @param response 当前响应
	 * @param authentication 当前认证
	 * @param status HTTP 状态
	 * @param code 受控错误编码
	 * @throws IOException 写入失败
	 */
	private void rejectSession(HttpServletRequest request, HttpServletResponse response, Authentication authentication,
			int status, SessionAudit code) throws IOException {
		code.publish(this.applicationEventPublisher, authentication);

		this.logoutHandler.logout(request, response, authentication);
		logger.debug("准入会话被拒绝 status={} businessCode={}", status, code);
		response.setStatus(status);
		response.setContentType("application/json;charset=UTF-8");
		response.setHeader("Cache-Control", "no-store");
		response.getWriter().write("{\"code\":" + status + ",\"msg\":\"登录状态或应用访问权限已失效，请重新登录或联系管理员。\"}");
	}

}
