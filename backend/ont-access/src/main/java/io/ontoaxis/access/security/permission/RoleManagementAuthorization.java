package io.ontoaxis.access.security.permission;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.PermissionResourceDTO;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.authorization.PermissionResourceDataProvider;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * 敏感角色管理入口的独立方法授权，供Spring Security PreAuthorize拦截调用。
 * <p>
 * 不承担通用功能/数据权限，不读取业务表，不进入业务Service，不创建事务或锁。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class RoleManagementAuthorization {

	private final ObjectProvider<PermissionResourceDataProvider> roleResources;

	private final AuthorizationService authorizationService;

	private final ObjectProvider<CurrentIdentityProvider> identityProviders;

	/**
	 * 按需取得角色数据来源和身份源，支持未装配角色管理的模块。
	 * @param roleResources 只读角色事实提供者
	 * @param authorizationService 当前请求授权
	 * @param identityProviders 受信任身份源
	 */
	public RoleManagementAuthorization(
			@Qualifier("rolePermissionDataProvider") ObjectProvider<PermissionResourceDataProvider> roleResources,
			AuthorizationService authorizationService, ObjectProvider<CurrentIdentityProvider> identityProviders) {
		this.roleResources = roleResources;
		this.authorizationService = authorizationService;
		this.identityProviders = identityProviders;
	}

	/**
	 * @return 当前主体是否为系统管理员
	 */
	public boolean administrator() {
		return this.authorizationService.currentAuthorization().roles().contains("system_admin");
	}

	/**
	 * @param roleId 目标角色
	 * @return 调用者是否覆盖目标有效权限
	 */
	public boolean covers(String roleId) {
		Set<String> current = this.authorizationService.currentPermissions();
		PermissionResourceDTO role = loadRolePermissions(roleId);
		return current.containsAll(role.permissionCodes());
	}

	/**
	 * @param codes 拟授予编码
	 * @return 是否允许委派
	 */
	public boolean grant(List<String> codes) {
		Set<String> current = this.authorizationService.currentPermissions();
		return current.containsAll(PermissionDelegationUtils.validatedCodes(codes));
	}

	/**
	 * @param roleId 目标角色
	 * @param codes 拟撤销编码
	 * @return 是否允许撤销目标实际持有的编码
	 */
	public boolean revoke(String roleId, List<String> codes) {
		Set<String> existing = new HashSet<>(PermissionDelegationUtils.validatedCodes(codes));
		existing.retainAll(loadRolePermissions(roleId).permissionCodes());
		return this.authorizationService.currentPermissions().containsAll(existing);
	}

	/**
	 * @param roleId 目标角色
	 * @param grants 新增集合
	 * @param revocations 撤销集合
	 * @return 是否允许差量提交
	 */
	public boolean change(String roleId, List<String> grants, List<String> revocations) {
		return grant(grants) && revoke(roleId, revocations);
	}

	/**
	 * @param roleId 目标角色
	 * @param issuer 分配时校验身份源，撤销时为空
	 * @return 是否允许管理成员
	 */
	public boolean members(String roleId, String issuer) {
		PermissionResourceDTO target = loadRolePermissions(roleId);
		return this.authorizationService.currentPermissions().containsAll(target.permissionCodes())
				&& (!target.builtin() || administrator())
				&& (issuer == null || this.identityProviders.getObject().isTrustedIssuer(issuer));
	}

	/**
	 * @param roleId 目标角色
	 * @return 模块公开的只读角色事实
	 */
	private PermissionResourceDTO loadRolePermissions(String roleId) {
		return this.roleResources.getObject().getResource(roleId);
	}

}
