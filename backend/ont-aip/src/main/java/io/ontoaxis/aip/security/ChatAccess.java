package io.ontoaxis.aip.security;

import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.stereotype.Component;

/**
 * 回放历史问答时按当前权限重新限制知识和模型内容。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class ChatAccess {

	private final AuthorizationService authorizationService;

	/**
	 * @param authorizationService 当前入口的授权
	 */
	public ChatAccess(AuthorizationService authorizationService) {
		this.authorizationService = authorizationService;
	}

	/**
	 * @param actor 当前访问者
	 * @param model 是否为模型答复
	 * @param wiki 是否依赖知识
	 * @return 允许回放时仍需逐条核对引用版本
	 */
	public boolean canReplay(AuthenticatedIdentity actor, boolean model, boolean wiki) {
		var grant = this.authorizationService.currentAuthorization();
		return grant.identity().issuer().equals(actor.issuer()) && grant.identity().subject().equals(actor.subject())
				&& (!model || grant.permissions().contains("system:llm-provider:execute"))
				&& (!wiki || grant.permissions().contains("wiki:article:read"));
	}

}
