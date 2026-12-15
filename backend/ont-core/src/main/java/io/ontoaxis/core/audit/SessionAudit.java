package io.ontoaxis.core.audit;

import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * 只记录本应用认证与准入结果，禁止传入原始请求、凭据或异常内容。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum SessionAudit {

	LOGIN_SUCCESS("登录成功"), LOGIN_FAILURE("登录失败"), AUTHORIZATION_FAILURE("登录授权读取失败"), LOGOUT("退出登录"),
	AUTHENTICATION_EXPIRED("登录已过期"), IDENTITY_NOT_ADMITTED("本地准入拒绝"), ACCESS_DENIED("访问被拒绝");

	private static final Logger logger = LoggerFactory.getLogger(SessionAudit.class);

	private final String summary;

	/**
	 * 定义固定的公开事件摘要。
	 * @param summary 摘要
	 */
	SessionAudit(String summary) {
		this.summary = summary;
	}

	/**
	 * 只读取已认证的签发者和稳定主体。认证失败时不推测用户身份。
	 * @param publisher 统一审计事件发布器
	 * @param authentication 会话身份，认证失败时为空
	 */
	public void publish(ApplicationEventPublisher publisher, Authentication authentication) {
		try {
			AuthenticatedIdentity actor = null;
			if (authentication != null && authentication.isAuthenticated()
					&& authentication.getPrincipal() instanceof OidcUser user) {
				actor = new AuthenticatedIdentity(user.getIssuer().toString(), user.getSubject(), null);
			}
			if (actor == null && this != LOGIN_FAILURE)
				return;
			publisher.publishEvent(
					new ChangeAuditLogDTO("SESSION", "keycloak", name(), actor, this.summary, null, null, null, null));
		}
		catch (RuntimeException exception) {
			logger.warn("会话审计发布失败，事件={}，分类={}", name(), exception.getClass().getSimpleName());
		}
	}

}
