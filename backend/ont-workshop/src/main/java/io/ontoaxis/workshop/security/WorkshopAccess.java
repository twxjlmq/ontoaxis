package io.ontoaxis.workshop.security;

import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.stereotype.Component;

/**
 * 发布校验与草稿试算的动态依赖授权。执行数据操作时仍由各资源入口核验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class WorkshopAccess {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkshopAccess.class);

	private final AuthorizationService authorizationService;

	/**
	 * @param authorizationService 请求内当前身份的有效授权
	 */
	public WorkshopAccess(AuthorizationService authorizationService) {
		this.authorizationService = authorizationService;
	}

	/** 检查对象绑定所需的实际读取能力。 */
	public void requireObjects(AuthenticatedIdentity actor, boolean graph) {
		var permissions = permissions(actor);
		if (!permissions.containsAll(Set.of("object:type:read", "object:instance:read"))
				|| graph && !permissions.contains("object:link:read"))
			throw denied();
	}

	/** 运行权限只覆盖发布快照，试算草稿另需工作定义查看权限。 */
	public void requireDraft(AuthenticatedIdentity actor) {
		if (!permissions(actor).contains("workshop:app:read"))
			throw denied();
	}

	/**
	 * @return 仅复用同一请求主体的授权结果
	 */
	private Set<String> permissions(AuthenticatedIdentity actor) {
		var grant = this.authorizationService.currentAuthorization();
		if (!grant.identity().issuer().equals(actor.issuer()) || !grant.identity().subject().equals(actor.subject()))
			throw denied();
		return grant.permissions();
	}

	/**
	 * @return 不回显受限资源的身份或内容
	 */
	private BusinessException denied() {
		LOG.warn("Workshop 绑定资源授权未通过");
		return new BusinessException(403, "WORKSHOP_BINDING_DENIED", "没有访问应用绑定资源的权限");
	}

}
