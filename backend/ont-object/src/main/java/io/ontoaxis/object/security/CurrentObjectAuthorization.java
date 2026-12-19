package io.ontoaxis.object.security;

import java.util.Set;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.service.ObjectSyncAuthorization;
import org.springframework.stereotype.Component;

/**
 * 从当前授权事实重新检查执行权限，不复用请求开始时的授权快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class CurrentObjectAuthorization implements ObjectSyncAuthorization {

	private static final SafeLogger LOG = SafeLogger.getLogger(CurrentObjectAuthorization.class);

	private static final Set<String> REQUIRED = Set.of("object:sync:execute", "object:sync:read", "object:type:read",
			"dataset:definition:read", "dataset:definition:execute", "pipeline:flow:read",
			"dataconnection:data-source:read", "dataconnection:data-source:execute");

	private final AuthorizationDataProvider authorizationDataProvider;

	private final RoleAdmissionLookup roleAdmissionLookup;

	/**
	 * 按签发方和主体检查停用状态与有效权限。
	 * @param authorizationDataProvider 当前授权复核
	 * @param roleAdmissionLookup 账号停用状态查询
	 */
	public CurrentObjectAuthorization(AuthorizationDataProvider authorizationDataProvider,
			RoleAdmissionLookup roleAdmissionLookup) {
		this.authorizationDataProvider = authorizationDataProvider;
		this.roleAdmissionLookup = roleAdmissionLookup;
	}

	@Override
	public void requireExecution(AuthenticatedIdentity actor) {
		verify(actor, REQUIRED, false);
	}

	@Override
	public void requireLinkExecution(AuthenticatedIdentity actor) {
		verify(actor,
				Set.of("object:link:execute", "object:link:read", "object:type:read", "object:instance:read",
						"dataset:definition:read", "dataset:definition:execute", "pipeline:flow:read",
						"dataconnection:data-source:read", "dataconnection:data-source:execute"),
				false);
	}

	/**
	 * 审批回调不能使用审核人的菜单权限。
	 * @param actor 动作原发起人
	 */
	public void requireActionExecution(AuthenticatedIdentity actor) {
		verify(actor, Set.of("object:action:execute", "object:action:read", "object:type:read", "object:instance:read",
				"object:link:read"), true);
	}

	/**
	 * 纯查询的模拟步骤只要求对象浏览权限。
	 * @param actor 当前执行人
	 */
	public void requireInstanceRead(AuthenticatedIdentity actor) {
		if (!allowed(actor, Set.of("object:type:read", "object:instance:read"))) {
			LOG.warn("场景对象读取权限已失效");
			throw new BusinessException(403, "OBJECT_READ_DENIED", "对象读取权限已失效");
		}
	}

	/**
	 * 每次操作以当前准入状态和授权为准。
	 * @param actor 当前操作人
	 * @param permissions 必须同时具备的权限
	 * @return 操作人有效且权限完整时为真
	 */
	private boolean allowed(AuthenticatedIdentity actor, Set<String> permissions) {
		return !this.roleAdmissionLookup.isSuspended(actor.issuer(), actor.subject())
				&& this.authorizationDataProvider.loadAuthorization(actor).permissions().containsAll(permissions);
	}

	/**
	 * 使用实时授权事实分别验证操作和来源权限。
	 * @param actor 负责人
	 * @param permissions 所需完整权限集合
	 * @param action 是否为动作执行授权
	 */
	private void verify(AuthenticatedIdentity actor, Set<String> permissions, boolean action) {
		if (!allowed(actor, permissions)) {
			LOG.warn("对象操作授权已失效 action={}", action);
			if (action)
				throw new BusinessException(403, "ACTION_DENIED", "动作执行权限已失效");
			throw new BusinessException(403, "OBJECT_SYNC_DENIED", "对象同步权限已失效");
		}
	}

}
