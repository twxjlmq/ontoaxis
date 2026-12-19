package io.ontoaxis.wiki.security;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Component;

/**
 * 其他模块发起授权检索或回放引用时，核对请求主体和 Wiki 的实时读取权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class WikiAccess {

	private static final SafeLogger LOG = SafeLogger.getLogger(WikiAccess.class);

	private final AuthorizationService authorizationService;

	/**
	 * @param authorizationService 入口请求范围内的有效权限
	 */
	public WikiAccess(AuthorizationService authorizationService) {
		this.authorizationService = authorizationService;
	}

	/**
	 * @param actor 当前访问者
	 */
	public void requireRead(AuthenticatedIdentity actor) {
		require(actor, false, false);
	}

	/**
	 * @param actor 当前请求主体
	 * @param editing 是否更新词条的向量索引
	 */
	public void requireModel(AuthenticatedIdentity actor, boolean editing) {
		require(actor, true, editing);
	}

	private void require(AuthenticatedIdentity actor, boolean model, boolean editing) {
		var grant = this.authorizationService.currentAuthorization();
		if (!grant.identity().issuer().equals(actor.issuer()) || !grant.identity().subject().equals(actor.subject())
				|| !grant.permissions().contains("wiki:article:read")
				|| (model && !grant.permissions().contains("system:llm-provider:execute"))
				|| (editing && !grant.permissions().contains("wiki:article:update"))) {
			LOG.warn("当前身份未获知识检索授权");
			throw new BusinessException(403, "WIKI_DENIED", "当前身份未获知识检索授权");
		}
	}

}
