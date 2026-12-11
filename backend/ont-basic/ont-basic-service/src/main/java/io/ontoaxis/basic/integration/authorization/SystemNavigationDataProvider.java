package io.ontoaxis.basic.integration.authorization;

import java.util.List;

import io.ontoaxis.basic.service.MenuService;
import io.ontoaxis.core.dto.NavigationItemDTO;
import io.ontoaxis.core.security.authorization.NavigationDataProvider;

import org.springframework.stereotype.Component;

/**
 * 适配菜单查询结果为导航数据，不承担事务或可见范围判断。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class SystemNavigationDataProvider implements NavigationDataProvider {

	private final MenuService menuService;

	/**
	 * @param menuService 菜单查询服务
	 */
	public SystemNavigationDataProvider(MenuService menuService) {
		this.menuService = menuService;
	}

	@Override
	public List<NavigationItemDTO> findMenus() {
		return this.menuService.listMenus()
			.stream()
			.map(menu -> new NavigationItemDTO(menu.id(), menu.parentId(), menu.menuType(), menu.name(), menu.icon(),
					menu.sortOrder(), menu.enabled(), menu.entryCode(), menu.version(), menu.routePath(),
					menu.accessPermissionCode(), menu.operations()))
			.toList();
	}

}
