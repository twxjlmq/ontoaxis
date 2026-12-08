package io.ontoaxis.access.service.impl;

import java.util.HashSet;
import java.util.Set;

import io.ontoaxis.access.service.DataScopeService;
import io.ontoaxis.access.service.impl.OidcIdentityProvider;
import io.ontoaxis.platform.dto.ResolvedDataScopeDTO;
import io.ontoaxis.platform.security.authorization.AuthorizationService;
import io.ontoaxis.platform.security.identity.DirectoryLookupBudget;
import io.ontoaxis.platform.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.platform.security.policy.DataScopeMode;
import io.ontoaxis.platform.web.BusinessException;

/**
 * 按操作关联的有效角色合并五种范围，目录未知时失败关闭；不跨角色串用全量范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultDataScopeService implements DataScopeService {

	private final OidcIdentityProvider oidcIdentityProvider;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final AuthorizationService authorizationService;

	/**
	 * 创建运行时范围解析器。
	 * @param roleDataScopeRepository 范围定义
	 * @param roleDataScopeTargetRepository 目标
	 * @param oidcIdentityProvider 当前人
	 * @param identityPlatformDirectory 实时目录
	 * @param authorizationService 中央功能权限决策
	 */
	public DefaultDataScopeService(OidcIdentityProvider oidcIdentityProvider,
			IdentityPlatformDirectory identityPlatformDirectory, AuthorizationService authorizationService) {
		this.oidcIdentityProvider = oidcIdentityProvider;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.authorizationService = authorizationService;
	}

	@Override
	public ResolvedDataScopeDTO resolveCurrentScope(String permissionCode) {
		// 中央范围引擎自身不产出越过功能授权的范围，业务入口仍使用RequiresPermission拦截。
		var authorization = this.authorizationService.currentSnapshot();
		if (!authorization.permissions().contains(permissionCode)) {
			throw new BusinessException(403, "PERMISSION_DENIED", "没有操作权限");
		}
		var identity = this.oidcIdentityProvider.getCurrentIdentity();
		var grants = authorization.scopes()
			.getOrDefault(permissionCode, java.util.List.of())
			.stream()
			.filter(scope -> identity.issuer().equals(scope.issuer()))
			.toList();
		if (grants.stream().anyMatch(scope -> scope.mode() == DataScopeMode.ALL))
			return new ResolvedDataScopeDTO(identity.issuer(), true, Set.of(), Set.of());
		Set<String> users = new HashSet<>(), departments = new HashSet<>();
		Set<String> ownDepartments = null;
		Set<String> ownDescendants = null;
		Set<String> checkedUsers = new HashSet<>(), checkedDepartments = new HashSet<>();
		var budget = new DirectoryLookupBudget();
		for (var scope : grants) {
			budget.check();
			switch (scope.mode()) {
				case SELF -> users.add(identity.subject());
				case DEPARTMENT, DEPARTMENT_AND_DESCENDANTS -> {
					assertDirectoryIssuer(identity.issuer());
					if (ownDepartments == null)
						ownDepartments = this.identityPlatformDirectory.findUserDepartmentIds(identity.subject());
					budget.check();
					if (scope.mode() == DataScopeMode.DEPARTMENT)
						departments.addAll(ownDepartments);
					else {
						if (ownDescendants == null)
							ownDescendants = this.identityPlatformDirectory
								.findDepartmentAndDescendantIds(ownDepartments);
						budget.check();
						departments.addAll(ownDescendants);
					}
				}
				case CUSTOM -> {
					assertDirectoryIssuer(identity.issuer());
					var targets = authorization.targets().get(scope.roleId());
					for (var user : targets.users())
						if (checkedUsers.add(user.id())) {
							budget.check();
							var current = this.identityPlatformDirectory.getUser(user.id());
							budget.check();
							if (current.enabled())
								users.add(current.id());
						}
					for (var department : targets.departments())
						if (checkedDepartments.add(department.id())) {
							budget.check();
							var current = this.identityPlatformDirectory.getDepartment(department.id());
							budget.check();
							departments.add(current.id());
						}
				}
				case ALL -> throw new IllegalStateException("全量范围应在合并前处理");
			}
			if (users.size() > 1000 || departments.size() > 1000)
				throw new BusinessException(503, "DATA_SCOPE_LIMIT", "合并数据范围超过上限");
		}
		return new ResolvedDataScopeDTO(identity.issuer(), false, users, departments);
	}

	/**
	 * 拒绝目录指向其它身份源。
	 * @param issuer 当前可信签发者
	 */
	private void assertDirectoryIssuer(String issuer) {
		if (!issuer.equals(this.identityPlatformDirectory.issuer()))
			throw new BusinessException(503, "IDENTITY_SOURCE_MISMATCH", "目录与登录身份源不一致");
	}

}
