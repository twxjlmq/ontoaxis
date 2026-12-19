package io.ontoaxis.mcp.integration;

import java.util.Set;
import io.ontoaxis.access.security.ExternalAuthentication;

import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.mcp.service.McpPersonalAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 个人令牌只发起请求，确认须来自本人的交互会话，不能经由外部认证完成。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class McpPersonalAccessAdapter implements McpPersonalAccess {

	private final CredentialService credentials;

	private final AuthorizationService authorization;

	/** 注入凭据状态与当前权限。 */
	public McpPersonalAccessAdapter(CredentialService credentials, AuthorizationService authorization) {
		this.credentials = credentials;
		this.authorization = authorization;
	}

	@Override
	public Token current(AuthenticatedIdentity actor, Set<String> required) {
		if (required.isEmpty()
				|| !(SecurityContextHolder.getContext().getAuthentication() instanceof ExternalAuthentication auth)
				|| !auth.isAuthenticated() || !actor.equals(auth.getPrincipal()) || auth.credential().clientId() != null
				|| !actor.issuer().equals(auth.credential().issuer())
				|| !actor.subject().equals(auth.credential().subject())
				|| !auth.credential().scopes().containsAll(required)
				|| !auth.authorization().permissions().containsAll(required))
			throw denied();
		return new Token(auth.credential().id(), auth.credential().version());
	}

	@Override
	public void recheck(AuthenticatedIdentity actor, Token token, Set<String> required) {
		var session = SecurityContextHolder.getContext().getAuthentication();
		if (required.isEmpty() || session == null || !session.isAuthenticated()
				|| session instanceof ExternalAuthentication)
			throw denied();
		var grant = authorization.currentAuthorization();
		if (!actor.equals(grant.identity()) || !grant.permissions().containsAll(required))
			throw denied();
		credentials.requirePersonal(actor, token.id(), token.version(), required);
	}

	private BusinessException denied() {
		return new BusinessException(403, "MCP_CONFIRMATION_DENIED", "请核对个人令牌、当前账号和工具确认权限");
	}

}
