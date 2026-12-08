package io.ontoaxis.access.security.permission;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ontoaxis.platform.dto.PermissionResourceDTO;
import io.ontoaxis.platform.security.authorization.AuthorizationService;
import io.ontoaxis.platform.security.authorization.PermissionResourceDataProvider;
import io.ontoaxis.platform.security.identity.CurrentIdentityProvider;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 敏感角色管理入口的独立方法授权，供Spring Security PreAuthorize拦截调用。
 * <p>
 * 不承担通用功能/数据权限，不读取业务表，不进入业务Service，不创建事务或锁。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class RoleManagementAuthorization {

	private final BeanFactory beanFactory;

	private final ObjectProvider<AuthorizationService> authorizationServices;

	private final ObjectProvider<CurrentIdentityProvider> identityProviders;

	/**
	 * 延迟读取当前请求授权和角色事实，避免提前创建业务Bean。
	 * @param beanFactory 只读角色事实提供者
	 * @param authorizationServices 当前请求授权
	 * @param identityProviders 受信任身份源
	 */
	public RoleManagementAuthorization(BeanFactory beanFactory,
			ObjectProvider<AuthorizationService> authorizationServices,
			ObjectProvider<CurrentIdentityProvider> identityProviders) {
		this.beanFactory = beanFactory;
		this.authorizationServices = authorizationServices;
		this.identityProviders = identityProviders;
	}

	/**
	 * @return 当前主体是否为系统管理员
	 */
	public boolean administrator() {
		return this.authorizationServices.getObject().currentSnapshot().roles().contains("system_admin");
	}

	/**
	 * @param roleId 目标角色
	 * @return 调用者是否覆盖目标有效权限
	 */
	public boolean covers(String roleId) {
		return permissions().containsAll(resource(roleId).permissionCodes());
	}

	/**
	 * @param codes 拟授予编码
	 * @return 是否允许委派
	 */
	public boolean grant(List<String> codes) {
		return permissions().containsAll(PermissionDelegationUtils.validatedCodes(codes));
	}

	/**
	 * @param roleId 目标角色
	 * @param codes 拟撤销编码
	 * @return 是否允许撤销目标实际持有的编码
	 */
	public boolean revoke(String roleId, List<String> codes) {
		Set<String> existing = new HashSet<>(PermissionDelegationUtils.validatedCodes(codes));
		existing.retainAll(resource(roleId).permissionCodes());
		return permissions().containsAll(existing);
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
		PermissionResourceDTO target = resource(roleId);
		return permissions().containsAll(target.permissionCodes()) && (!target.builtin() || administrator())
				&& (issuer == null || this.identityProviders.getObject().isTrustedIssuer(issuer));
	}

	/**
	 * @return 当前请求有效权限，不自行刷新
	 */
	private Set<String> permissions() {
		return this.authorizationServices.getObject().currentSnapshot().permissions();
	}

	/**
	 * @param roleId 目标角色
	 * @return 模块公开的只读角色事实
	 */
	private PermissionResourceDTO resource(String roleId) {
		return this.beanFactory.getBean("rolePermissionDataProvider", PermissionResourceDataProvider.class)
			.getResource(roleId);
	}

}
