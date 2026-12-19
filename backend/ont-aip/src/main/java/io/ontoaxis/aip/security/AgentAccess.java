package io.ontoaxis.aip.security;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Component;

/**
 * 按助手的变量和工具动态检查权限，限制发布及试用的执行主体。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class AgentAccess {

	private static final SafeLogger LOG = SafeLogger.getLogger(AgentAccess.class);

	private final AuthorizationService authorizationService;

	/**
	 * @param authorizationService 当前主体的有效授权
	 */
	public AgentAccess(AuthorizationService authorizationService) {
		this.authorizationService = authorizationService;
	}

	/**
	 * @param actor 本人身份，必须与有效授权一致
	 * @param permissions 当前操作需要的动态权限
	 */
	public void require(AuthenticatedIdentity actor, String... permissions) {
		checkedPermissions(actor, permissions);
	}

	/**
	 * @param actor 当前套件负责人
	 * @return 进入独立评估目录后可用于限制目标类型的本次授权
	 */
	public Set<String> evaluationPermissions(AuthenticatedIdentity actor) {
		return checkedPermissions(actor, "aip:agent:read");
	}

	private Set<String> checkedPermissions(AuthenticatedIdentity actor, String... permissions) {
		var grant = this.authorizationService.currentAuthorization();
		if (!grant.identity().issuer().equals(actor.issuer()) || !grant.identity().subject().equals(actor.subject())
				|| !grant.permissions().containsAll(List.of(permissions))) {
			LOG.warn("助手依赖的资源授权不足");
			throw new BusinessException(403, "AGENT_DENIED", "请检查助手和所依赖资源的操作权限");
		}
		return grant.permissions();
	}

}
