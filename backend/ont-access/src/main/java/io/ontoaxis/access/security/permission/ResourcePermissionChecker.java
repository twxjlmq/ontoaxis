package io.ontoaxis.access.security.permission;

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.UUID;

import io.ontoaxis.access.service.DataScopeService;
import io.ontoaxis.platform.dto.AuthorizationSnapshotDTO;
import io.ontoaxis.platform.dto.CheckedEntryDTO;
import io.ontoaxis.platform.dto.PermissionResourceDTO;
import io.ontoaxis.platform.dto.ResolvedDataScopeDTO;
import io.ontoaxis.platform.security.authorization.AuthorizationService;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.BusinessException;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 统一取得注解目标并校验数据范围，不承担敏感管理策略或业务版本校验。
 * <p>
 * 功能权限已由 Advisor 优先检查；数据来源只返回可信事实。本类不创建事务或锁。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class ResourcePermissionChecker {

	private final BeanFactory beanFactory;

	private final ObjectProvider<AuthorizationService> authorizationServices;

	private final ObjectProvider<DataScopeService> dataScopeServices;

	private final PermissionParameterResolver permissionParameterResolver = new PermissionParameterResolver();

	/**
	 * 注入访问能力和资源 Bean 的查找入口，避免提前创建业务数据来源。
	 * @param beanFactory 按显式名称或资源标识查找可信提供者
	 * @param authorizationServices 当前可信授权快照
	 * @param dataScopeServices 按操作权限合并角色范围
	 */
	public ResourcePermissionChecker(BeanFactory beanFactory,
			ObjectProvider<AuthorizationService> authorizationServices,
			ObjectProvider<DataScopeService> dataScopeServices) {
		this.beanFactory = beanFactory;
		this.authorizationServices = authorizationServices;
		this.dataScopeServices = dataScopeServices;
	}

	/**
	 * 按当前注解检查资源及数据范围，成功后返回可信审计和版本元数据。
	 * @param permission 当前入口注解
	 * @param method 实际入口方法
	 * @param arguments 已绑定参数
	 * @return 当前调用的检查结果
	 */
	public CheckedEntryDTO check(RequiresPermission permission, Method method, Object[] arguments) {
		AuthorizationSnapshotDTO authorization = this.authorizationServices.getObject().currentSnapshot();
		boolean administrator = authorization.roles().contains("system_admin");
		PermissionResourceDTO resource = loadResource(permission, method, arguments);
		if (resource != null && resource.dataScoped()) {
			ResolvedDataScopeDTO scope = this.dataScopeServices.getObject().resolveCurrentScope(permission.value());
			if (!scope.allows(resource.ownerIssuer(), resource.ownerSubject(), resource.departmentId())) {
				throw new BusinessException(403, "DATA_PERMISSION_DENIED", "没有该记录的数据操作权限");
			}
		}
		return new CheckedEntryDTO(authorization.identity(), resource == null ? null : resource.id(),
				resource == null ? null : resource.version(), resource != null && administrator && !resource.builtin());
	}

	/**
	 * 根据注解明确的数据来源读取单条事实，并核对返回目标。
	 * @param permission 入口声明
	 * @param method 方法
	 * @param arguments 参数
	 * @return 可信资源；未声明单条目标时为空
	 */
	private PermissionResourceDTO loadResource(RequiresPermission permission, Method method, Object[] arguments) {
		if (permission.resourceId().isEmpty()) {
			if (!permission.dataProvider().isEmpty()) {
				throw new IllegalStateException("提供者配置缺少目标参数");
			}
			return null;
		}
		String resourceId = this.permissionParameterResolver.stringValue(permission.resourceId(), method, arguments);
		PermissionResourceDTO resource = new ResourceDataProviderResolver(this.beanFactory)
			.resolve(permission.value(), permission.dataProvider())
			.getResource(resourceId);

		if (resource == null || !sameTarget(resourceId, resource.id())) {
			throw new IllegalStateException("资源数据来源返回的目标与请求不一致");
		}
		return resource;
	}

	/**
	 * @param left 请求标识 @param right 数据来源标识 @return 字符串相等或同一 UUID
	 */
	private boolean sameTarget(String left, String right) {
		if (Objects.equals(left, right)) {
			return true;
		}
		try {
			return UUID.fromString(left).equals(UUID.fromString(right));
		}
		catch (RuntimeException exception) {
			return false;
		}
	}

}
