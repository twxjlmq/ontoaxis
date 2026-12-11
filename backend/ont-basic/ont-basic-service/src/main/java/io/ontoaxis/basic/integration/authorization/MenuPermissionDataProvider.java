package io.ontoaxis.basic.integration.authorization;

import java.util.Set;

import io.ontoaxis.basic.service.MenuService;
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
public class MenuPermissionDataProvider implements PermissionResourceDataProvider {

	private final MenuService menuService;

	/**
	 * @param menuService 资源事实查询服务
	 */
	public MenuPermissionDataProvider(MenuService menuService) {
		this.menuService = menuService;
	}

	@Override
	public Set<String> resourceTypes() {
		return Set.of("system:menu");
	}

	@Override
	public PermissionResourceDTO getResource(String resourceId) {
		return this.menuService.getPermissionResource(resourceId);
	}

}
