package io.ontoaxis.basic.integration.authorization;

import java.util.Set;

import io.ontoaxis.basic.service.AuthorizationQueryService;
import io.ontoaxis.core.dto.PermissionResourceDTO;
import io.ontoaxis.core.security.authorization.PermissionResourceDataProvider;

import org.springframework.stereotype.Component;

/**
 * 委托业务服务提供资源事实；不管理事务，也不判断当前用户权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class RolePermissionDataProvider implements PermissionResourceDataProvider {

	private final AuthorizationQueryService authorizationQueryService;

	/**
	 * @param authorizationQueryService 资源事实查询服务
	 */
	public RolePermissionDataProvider(AuthorizationQueryService authorizationQueryService) {
		this.authorizationQueryService = authorizationQueryService;
	}

	@Override
	public Set<String> resourceTypes() {
		return Set.of("system:role");
	}

	@Override
	public PermissionResourceDTO getResource(String resourceId) {
		return this.authorizationQueryService.getRoleResource(resourceId);
	}

}
