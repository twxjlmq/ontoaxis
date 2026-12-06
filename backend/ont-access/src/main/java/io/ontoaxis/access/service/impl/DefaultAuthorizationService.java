package io.ontoaxis.access.service.impl;

import java.util.HashSet;
import java.util.Set;

import io.ontoaxis.access.repository.AuthorizationWriteLock;
import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.access.service.support.OidcIdentityProvider;
import io.ontoaxis.access.service.support.PermissionCatalogService;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.web.BusinessException;

import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 只判定当前有效权限，并在已有写事务中加锁后复验授权。
 * <p>
 * 使用{@link OidcIdentityProvider}取得可信主体，并按{@link PermissionCatalogService}过滤仍有效的代码声明。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultAuthorizationService implements AuthorizationService {

	private final RolePermissionRepository rolePermissionRepository;

	private final OidcIdentityProvider oidcIdentityProvider;

	private final PermissionCatalogService permissionCatalogService;

	private final AuthorizationWriteLock authorizationWriteLock;

	/**
	 * 装配此服务的明确协作者。
	 * @param rolePermissionRepository 角色权限关联
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param permissionCatalogService 代码声明权限目录
	 * @param authorizationWriteLock 授权变更事务锁与数据库可用性
	 */
	public DefaultAuthorizationService(RolePermissionRepository rolePermissionRepository,
			OidcIdentityProvider oidcIdentityProvider, PermissionCatalogService permissionCatalogService,
			AuthorizationWriteLock authorizationWriteLock) {
		this.rolePermissionRepository = rolePermissionRepository;
		this.oidcIdentityProvider = oidcIdentityProvider;
		this.permissionCatalogService = permissionCatalogService;
		this.authorizationWriteLock = authorizationWriteLock;
	}

	@Override
	public void checkPermission(String permissionCode, boolean write) {
		if (write) {
			requirePermissionForWrite(permissionCode);
		}
		else {
			requirePermission(permissionCode);
		}
	}

	@Override
	public Set<String> currentPermissions() {
		Set<String> result = new HashSet<>(this.rolePermissionRepository
			.findEffectivePermissionCodes(this.oidcIdentityProvider.getCurrentIdentity()));
		result.retainAll(
				this.permissionCatalogService.findDefinitions().stream().map(PermissionDefinition::code).toList());
		return Set.copyOf(result);
	}

	/**
	 * 检查当前身份是否持有指定权限。
	 * @param code 稳定权限编码
	 */
	@Override
	public void requirePermission(String code) {
		if (!currentPermissions().contains(code)) {
			throw new BusinessException(403, "PERMISSION_DENIED", "没有操作权限");
		}
	}

	/**
	 * 在已有事务中锁定授权变更并实时复验。
	 * @param code 稳定权限编码
	 */
	@Override
	public void requirePermissionForWrite(String code) {
		if (!TransactionSynchronizationManager.isActualTransactionActive()) {
			throw new IllegalStateException("写入鉴权需要已有事务");
		}
		this.authorizationWriteLock.acquireAuthorizationWriteLock();
		requirePermission(code);
	}

}
