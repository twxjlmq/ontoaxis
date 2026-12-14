package io.ontoaxis.access.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.ontoaxis.access.service.NavigationService;
import io.ontoaxis.core.dto.NavigationItemDTO;
import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.authorization.NavigationDataProvider;
import io.ontoaxis.core.util.InternalRoutePathUtils;

import org.springframework.stereotype.Service;

/**
 * 根据请求权限上下文过滤系统提供的导航配置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultNavigationService implements NavigationService {

	private final NavigationDataProvider navigationDataProvider;

	private final AuthorizationService authorizationService;

	/**
	 * 创建导航执行器。
	 * @param navigationDataProvider 系统导航配置读取端
	 * @param authorizationService 当前权限执行上下文
	 */
	public DefaultNavigationService(NavigationDataProvider navigationDataProvider,
			AuthorizationService authorizationService) {
		this.navigationDataProvider = navigationDataProvider;
		this.authorizationService = authorizationService;
	}

	/**
	 * @return 具有有效入口和启用祖先的当前导航
	 */
	@Override
	public List<NavigationItemDTO> findVisibleMenus() {

		Set<String> permissions = this.authorizationService.currentPermissions();
		List<NavigationItemDTO> menus = this.navigationDataProvider.findMenus();
		Map<String, NavigationItemDTO> byId = menus.stream()
			.collect(Collectors.toMap(NavigationItemDTO::id, Function.identity()));

		Set<String> visible = new HashSet<>();
		for (NavigationItemDTO menu : menus) {

			if (menu.menuType() != MenuType.PAGE || !InternalRoutePathUtils.isValid(menu.routePath())
					|| menu.accessPermissionCode() == null || !permissions.contains(menu.accessPermissionCode())) {
				continue;
			}

			visible.addAll(visiblePath(menu, byId));
		}
		return menus.stream().filter(menu -> visible.contains(menu.id())).toList();

	}

	/**
	 * 整条父链必须启用并能在八层内到达应用根节点，否则隐藏该页面。
	 * @param page 已通过页面权限检查的菜单
	 * @param byId 本次导航的菜单索引
	 * @return 页面与父节点标识，无效路径返回空集
	 */
	private Set<String> visiblePath(NavigationItemDTO page, Map<String, NavigationItemDTO> byId) {
		Set<String> path = new HashSet<>();
		NavigationItemDTO current = page;
		while (current.enabled() && path.add(current.id()) && path.size() <= 8) {
			if (current.parentId() == null) {
				return current.menuType() == MenuType.APPLICATION ? path : Set.of();
			}
			current = byId.get(current.parentId());
			if (current == null || !current.menuType().canContainChildren()) {
				return Set.of();
			}
		}
		return Set.of();
	}

}
