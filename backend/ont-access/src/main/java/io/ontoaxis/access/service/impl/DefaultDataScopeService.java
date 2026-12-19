package io.ontoaxis.access.service.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.authorization.DataScopeService;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryLookupBudget;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.policy.DataScopeMode;

import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 仅合并授予当前操作的角色。部门在查询前转换为 SSO 当前成员，历史记录跟随创建人调动。
 * <p>
 * 在同一请求、同一授权快照内按操作复用结果，按部门复用直接成员。无请求时只在本次计算内复用。 目录故障或范围超限时中止，不返回部分结果。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultDataScopeService implements DataScopeService {

	private static final String SCOPE_ATTRIBUTE = DefaultDataScopeService.class.getName() + ".scopes";

	private static final int MAX_TARGETS = 1000;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final AuthorizationService authorizationService;

	/**
	 * 创建运行时范围解析器。
	 * @param identityPlatformDirectory 实时目录
	 * @param authorizationService 中央功能权限决策
	 */
	public DefaultDataScopeService(IdentityPlatformDirectory identityPlatformDirectory,
			AuthorizationService authorizationService) {
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.authorizationService = authorizationService;
	}

	@Override
	public UserDataScopeDTO getCurrentUserDataScope(String permissionCode) {
		EffectiveAuthorizationDTO authorization = this.authorizationService.currentAuthorization();
		if (!authorization.permissions().contains(permissionCode)) {
			throw new BusinessException(403, "PERMISSION_DENIED", "没有操作权限");
		}
		RequestScopes scopes = getRequestScopes(authorization);
		return scopes.operations.computeIfAbsent(permissionCode, code -> calculateDataScope(scopes, code));
	}

	/**
	 * @param authorization 当前身份及凭据对应的有效授权
	 * @return 与该快照绑定的请求内结果，切换身份或凭据后不能复用
	 */
	private RequestScopes getRequestScopes(EffectiveAuthorizationDTO authorization) {
		RequestAttributes request = RequestContextHolder.getRequestAttributes();
		if (request == null) {
			return new RequestScopes(authorization);
		}
		if (request.getAttribute(SCOPE_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST) instanceof RequestScopes current
				&& current.authorization == authorization) {
			return current;
		}
		RequestScopes scopes = new RequestScopes(authorization);
		request.setAttribute(SCOPE_ATTRIBUTE, scopes, RequestAttributes.SCOPE_REQUEST);
		return scopes;
	}

	/**
	 * 先合并指定目标，再展开部门，避免重叠角色反复请求目录。
	 * @param scopes 本次请求的可信事实
	 * @param permissionCode 当前操作
	 * @return 已去重的创建人范围
	 */
	private UserDataScopeDTO calculateDataScope(RequestScopes scopes, String permissionCode) {
		EffectiveAuthorizationDTO authorization = scopes.authorization;
		String issuer = authorization.identity().issuer();
		String subject = authorization.identity().subject();
		List<RoleDataScopeDTO> grants = authorization.scopes()
			.getOrDefault(permissionCode, List.of())
			.stream()
			.filter(scope -> issuer.equals(scope.issuer()))
			.toList();
		if (grants.stream().anyMatch(scope -> scope.mode() == DataScopeMode.ALL)) {
			return new UserDataScopeDTO(issuer, true, Set.of());
		}
		Set<String> users = new HashSet<>();
		Set<String> selectedUsers = new HashSet<>();
		Set<String> departments = new HashSet<>();
		boolean direct = false;
		boolean descendants = false;
		for (RoleDataScopeDTO grant : grants) {
			switch (grant.mode()) {
				case SELF -> users.add(subject);
				case DEPARTMENT -> direct = true;
				case DEPARTMENT_AND_DESCENDANTS -> descendants = true;
				case CUSTOM -> {
					RoleDataScopeTargetsDTO targets = authorization.targets().get(grant.roleId());
					if (targets == null) {
						throw new BusinessException(503, "DATA_SCOPE_UNAVAILABLE", "指定范围配置不完整");
					}
					for (DirectoryUser user : targets.users()) {
						selectedUsers.add(user.id());
					}
					for (DirectoryDepartment department : targets.departments()) {
						departments.add(department.id());
					}
					checkLimit(selectedUsers.size());
					checkLimit(departments.size());
				}
				case ALL -> throw new IllegalStateException("全量范围应在合并前处理");
			}
		}
		if (!direct && !descendants && selectedUsers.isEmpty() && departments.isEmpty()) {
			return new UserDataScopeDTO(issuer, false, users);
		}
		if (!issuer.equals(this.identityPlatformDirectory.issuer())) {
			throw new BusinessException(503, "IDENTITY_SOURCE_MISMATCH", "目录与登录身份源不一致");
		}
		DirectoryLookupBudget budget = new DirectoryLookupBudget();
		if (direct || descendants) {
			departments.addAll(findCurrentDepartments(scopes, descendants, budget));
		}
		checkLimit(departments.size());
		for (String departmentId : departments) {
			budget.check();
			Set<String> members = scopes.members.computeIfAbsent(departmentId,
					this.identityPlatformDirectory::findDepartmentMemberIds);
			users.addAll(members);
			checkLimit(users.size());
		}
		for (String userId : selectedUsers) {
			budget.check();
			DirectoryUser user = scopes.users.computeIfAbsent(userId, this.identityPlatformDirectory::getUser);
			if (user.enabled()) {
				users.add(user.id());
			}
			checkLimit(users.size());
		}
		budget.check();
		return new UserDataScopeDTO(issuer, false, users);
	}

	/**
	 * 直属和下级两种授权同时存在时只展开一次。自定义部门不经过此处。
	 * @param scopes 同一请求的目录读取结果
	 * @param descendants 是否包含下级
	 * @param budget 当前操作的目录总预算
	 * @return 登录用户所在的部门范围
	 */
	private Set<String> findCurrentDepartments(RequestScopes scopes, boolean descendants,
			DirectoryLookupBudget budget) {
		if (scopes.directDepartments == null) {
			scopes.directDepartments = this.identityPlatformDirectory
				.findUserDepartmentIds(scopes.authorization.identity().subject());
		}
		budget.check();
		if (!descendants || scopes.directDepartments.isEmpty()) {
			return scopes.directDepartments;
		}
		if (scopes.departmentTree == null) {
			scopes.departmentTree = this.identityPlatformDirectory
				.findDepartmentAndDescendantIds(scopes.directDepartments);
		}
		return scopes.departmentTree;
	}

	/**
	 * @param size 去重后的目标数量
	 */
	private void checkLimit(int size) {
		if (size > MAX_TARGETS) {
			throw new BusinessException(503, "DATA_SCOPE_LIMIT", "合并数据范围超过上限");
		}
	}

	/**
	 * 仅保存当前授权快照已成功读取的目录事实和完整操作范围。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private static final class RequestScopes {

		private final EffectiveAuthorizationDTO authorization;

		private final Map<String, UserDataScopeDTO> operations = new HashMap<>();

		private final Map<String, Set<String>> members = new HashMap<>();

		private final Map<String, DirectoryUser> users = new HashMap<>();

		private Set<String> directDepartments;

		private Set<String> departmentTree;

		/**
		 * @param authorization 当前请求有效授权
		 */
		private RequestScopes(EffectiveAuthorizationDTO authorization) {
			this.authorization = authorization;
		}

	}

}
