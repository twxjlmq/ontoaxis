package io.ontoaxis.access.service.impl;

import java.util.Set;

import io.ontoaxis.platform.dto.AuthorizationSnapshotDTO;
import io.ontoaxis.platform.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.platform.security.authorization.AuthorizationService;
import io.ontoaxis.platform.security.context.AuthorizationContextInitializer;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.CurrentIdentityProvider;
import io.ontoaxis.platform.web.BusinessException;

/**
 * 执行请求级授权快照判定；请求内统一复用授权快照，不提供接口级刷新开关，不使用会话长期权限缓存。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultAuthorizationService implements AuthorizationService, AuthorizationContextInitializer {

	private final AuthorizationDataProvider authorizationDataProvider;

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ThreadLocal<AuthorizationSnapshotDTO> requestSnapshot = new ThreadLocal<>();

	/**
	 * 创建授权执行端。
	 * @param authorizationDataProvider 系统授权配置读取端
	 * @param currentIdentityProvider 可信当前主体
	 */
	public DefaultAuthorizationService(AuthorizationDataProvider authorizationDataProvider,
			CurrentIdentityProvider currentIdentityProvider) {
		this.authorizationDataProvider = authorizationDataProvider;
		this.currentIdentityProvider = currentIdentityProvider;
	}

	@Override
	public void initialize(AuthenticatedIdentity identity) {
		this.requestSnapshot.set(this.authorizationDataProvider.loadAuthorization(identity));
	}

	@Override
	public void clear() {
		this.requestSnapshot.remove();
	}

	@Override
	public AuthorizationSnapshotDTO currentSnapshot() {
		AuthenticatedIdentity identity = this.currentIdentityProvider.getCurrentIdentity();
		AuthorizationSnapshotDTO snapshot = this.requestSnapshot.get();
		if (snapshot != null && snapshot.identity().issuer().equals(identity.issuer())
				&& snapshot.identity().subject().equals(identity.subject())) {
			return snapshot;
		}
		return this.authorizationDataProvider.loadAuthorization(identity);
	}

	@Override
	public Set<String> currentPermissions() {
		return currentSnapshot().permissions();
	}

	@Override
	public void checkPermission(String permissionCode) {
		requirePermission(permissionCode);
	}

	@Override
	public void requirePermission(String code) {
		if (!currentPermissions().contains(code)) {
			throw new BusinessException(403, "PERMISSION_DENIED", "没有操作权限");
		}
	}

}
