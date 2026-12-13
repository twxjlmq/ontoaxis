package io.ontoaxis.access.service.impl;

import java.util.ArrayList;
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
	public List<NavigationItemDTO> navigation() {

		Set<String> permissions = this.authorizationService.currentPermissions();
		List<NavigationItemDTO> menus = this.navigationDataProvider.findMenus();
		Map<String, NavigationItemDTO> byId = menus.stream()
			.collect(Collectors.toMap(NavigationItemDTO::id, Function.identity()));

		Set<String> visible = new HashSet<>();
		for (NavigationItemDTO menu : menus) {

			if (!(menu.menuType() == MenuType.PAGE)
					|| !io.ontoaxis.core.util.InternalRoutePathUtils.isValid(menu.routePath())
					|| menu.accessPermissionCode() == null || !permissions.contains(menu.accessPermissionCode())) {
				continue;
			}

			List<String> ancestors = new ArrayList<>();
			NavigationItemDTO cursor = menu;
			Set<String> visited = new HashSet<>();
			boolean valid = true;
			while (cursor != null) {
				if (!cursor.enabled() || !visited.add(cursor.id()) || visited.size() > 8) {
					valid = false;
					break;
				}
				ancestors.add(cursor.id());
				if (cursor.parentId() == null) {
					// 仅有有效应用祖先的页面进入导航，不为存储中的游离页面生成应用。
					if (cursor.menuType() != MenuType.APPLICATION) {
						valid = false;
					}
					break;
				}
				cursor = byId.get(cursor.parentId());
				if (cursor == null || !(cursor.menuType().canContainChildren())) {
					valid = false;
					break;
				}
			}
			if (valid) {
				visible.addAll(ancestors);
			}
		}
		return menus.stream().filter(menu -> visible.contains(menu.id())).toList();

	}

}
