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

	/** 对话组件按正式运行权限校验，应用本身不授予模型和助手权限。 */
	public void requireAgent(AuthenticatedIdentity actor) {
		if (!permissions(actor)
			.containsAll(Set.of("aip:agent:read", "aip:agent:execute", "system:llm-provider:execute")))
			throw denied();
	}

	/** 保存的筛选条件和静态标识也须在当前访问者的对象权限范围内。 */
	public void requireSavedSets(AuthenticatedIdentity actor) {
		if (!permissions(actor).containsAll(Set.of("object:set:read", "object:type:read", "object:instance:read")))
			throw denied();
	}

	/** 校验从其他资源入口发起的已发布组件调用。 */
	public void requireRun(AuthenticatedIdentity actor) {
		if (!permissions(actor).contains("workshop:app:run"))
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
