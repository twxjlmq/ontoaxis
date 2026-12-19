package io.ontoaxis.automation.security;

import java.util.Set;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 页面试运行和发布沿用当前请求的授权，后台领取和恢复每次重读规则负责人的资格。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class AutomationExecutionAccess {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationExecutionAccess.class);

	private static final Set<String> RULE = Set.of("automation:rule:read", "automation:rule:execute");

	private static final Set<String> OBJECT = Set.of("object:type:read", "object:instance:read");

	private static final Set<String> ACTION = Set.of("object:action:read", "object:action:execute", "object:type:read",
			"object:instance:read", "object:link:read");

	private static final Set<String> FUNCTION = Set.of("logic:function:read", "logic:function:execute");

	private final AuthorizationService authorizationService;

	private final AuthorizationDataProvider authorizationDataProvider;

	private final RoleAdmissionLookup roleAdmissionLookup;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	/**
	 * @param authorizationService 请求级有效权限
	 * @param authorizationDataProvider 后台执行资格读取
	 * @param roleAdmissionLookup 本地账号准入状态
	 * @param identityPlatformDirectory 可信身份目录
	 */
	public AutomationExecutionAccess(AuthorizationService authorizationService,
			AuthorizationDataProvider authorizationDataProvider, RoleAdmissionLookup roleAdmissionLookup,
			IdentityPlatformDirectory identityPlatformDirectory) {
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.authorizationService = authorizationService;
		this.authorizationDataProvider = authorizationDataProvider;
		this.roleAdmissionLookup = roleAdmissionLookup;
	}

	/**
	 * @param actor 规则负责人
	 * @param definition 当前要执行的规则版本
	 */
	public void authorize(AuthenticatedIdentity actor, AutomationDefinitionDTO definition) {
		if (RequestContextHolder.getRequestAttributes() != null)
			verify(actor, definition, this.authorizationService.currentAuthorization());
		else
			authorizeWorker(actor, definition);
	}

	/**
	 * 订阅行锁内仅使用本地权限与停用事实，外部目录在实际执行前单独复核。
	 * @param actor 订阅人
	 * @param definition 发布定义
	 */
	public void authorizeSampling(AuthenticatedIdentity actor, AutomationDefinitionDTO definition) {
		if (this.roleAdmissionLookup.isSuspended(actor.issuer(), actor.subject()))
			throw denied("SUSPENDED");
		verify(actor, definition, this.authorizationDataProvider.loadAuthorization(actor));
	}

	/**
	 * 后台执行及审核回调必须使用原申请人，不能复用审核人的请求授权。
	 * @param actor 固定执行人
	 * @param definition 固定版本的规则
	 * @return 由当前身份目录确认的执行身份
	 */
	public AuthenticatedIdentity authorizeWorker(AuthenticatedIdentity actor, AutomationDefinitionDTO definition) {
		if (!actor.issuer().equals(this.identityPlatformDirectory.issuer()))
			throw denied("ISSUER");
		if (this.roleAdmissionLookup.isSuspended(actor.issuer(), actor.subject()))
			throw denied("SUSPENDED");
		DirectoryUser user = this.identityPlatformDirectory.getUser(actor.subject());
		if (!user.enabled() || !actor.subject().equals(user.id()))
			throw denied("DIRECTORY");
		AuthenticatedIdentity current = new AuthenticatedIdentity(actor.issuer(), user.id(), user.username(),
				user.displayName());
		verify(current, definition, this.authorizationDataProvider.loadAuthorization(current));
		return current;
	}

	/**
	 * @param actor 执行人
	 * @param definition 规则
	 * @param grant 按入口选择的当前权限
	 */
	private void verify(AuthenticatedIdentity actor, AutomationDefinitionDTO definition,
			EffectiveAuthorizationDTO grant) {
		if (!grant.identity().issuer().equals(actor.issuer()) || !grant.identity().subject().equals(actor.subject()))
			throw denied("IDENTITY");
		Set<String> permissions = grant.permissions();
		if (!permissions.containsAll(RULE))
			throw denied("RULE");
		boolean allowed = switch (definition.triggerType()) {
			case "TIME" -> true;
			case "OBJECT", "OBJECT_SET" -> permissions.containsAll(OBJECT);
			case "DATASET" -> permissions.contains("dataset:definition:read");
			default -> false;
		};
		if (!allowed)
			throw denied("SOURCE");
		if (definition.usesSavedSet() && !permissions.contains("object:set:read"))
			throw denied("SAVED_SET");
		if (definition.readsObjectSets() && !permissions.containsAll(OBJECT))
			throw denied("FUNCTION_OBJECT_SET");
		if ((!definition.functionId().isEmpty() || definition.includes("FUNCTION"))
				&& !permissions.containsAll(FUNCTION))
			throw denied("FUNCTION");
		if (definition.includes("AGENT") && !permissions
			.containsAll(Set.of("aip:agent:read", "aip:agent:execute", "system:llm-provider:execute")))
			throw denied("AGENT");
		if ((!definition.actionId().isEmpty() || definition.includes("ACTION")) && !permissions.containsAll(ACTION))
			throw denied("ACTION");
		LOG.trace("自动化执行授权通过 triggerType={}", definition.triggerType());
	}

	/**
	 * @return 本次运行历史可见的事件来源类别
	 */
	public Set<String> visibleSources(AuthenticatedIdentity actor) {
		EffectiveAuthorizationDTO grant = RequestContextHolder.getRequestAttributes() != null
				? this.authorizationService.currentAuthorization()
				: this.authorizationDataProvider.loadAuthorization(actor);
		if (!grant.identity().issuer().equals(actor.issuer()) || !grant.identity().subject().equals(actor.subject())
				|| !grant.permissions().contains("automation:rule:read"))
			throw denied("HISTORY");
		Set<String> sources = new java.util.HashSet<>();
		if (grant.permissions().containsAll(OBJECT))
			sources.add("OBJECT");
		if (grant.permissions().contains("object:set:read"))
			sources.add("SET");
		if (grant.permissions().contains("dataset:definition:read"))
			sources.add("DATASET");
		return Set.copyOf(sources);
	}

	/**
	 * @param stage 受控的拒绝原因
	 * @return 不暴露资源归属的授权拒绝
	 */
	private BusinessException denied(String stage) {
		LOG.warn("自动化执行授权未通过 stage={}", stage);
		return new BusinessException(403, "AUTOMATION_DENIED", "请检查自动化、事件来源和效果的执行权限");
	}

}
