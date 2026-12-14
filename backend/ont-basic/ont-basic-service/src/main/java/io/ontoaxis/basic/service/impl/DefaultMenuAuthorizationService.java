package io.ontoaxis.basic.service.impl;

import java.util.List;

import io.ontoaxis.basic.dto.AuthorizationMenuDTO;
import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.basic.repository.MenuRepositoryOperations;
import io.ontoaxis.basic.service.MenuAuthorizationService;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.stereotype.Service;

/**
 * 读取菜单拥有模块持久路由与操作绑定，构建完整角色授权目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultMenuAuthorizationService implements MenuAuthorizationService {

	private final MenuRepositoryOperations menuRepository;

	/**
	 * 装配目录查询。
	 * @param menuRepository 本模块菜单仓储
	 */
	public DefaultMenuAuthorizationService(MenuRepositoryOperations menuRepository) {
		this.menuRepository = menuRepository;
	}

	@Override
	public List<AuthorizationMenuDTO> findAuthorizationMenus() {
		List<MenuDTO> menus = this.menuRepository.findMenus();
		if (menus.size() > 500)
			throw new BusinessException(503, "MENU_LIMIT", "菜单目录超出上限");

		return menus.stream()
			.map(menu -> new AuthorizationMenuDTO(menu.id(), menu.parentId(), menu.name(), menu.menuType(), menu.icon(),
					menu.entryCode(),
					menu.accessPermissionCode() == null ? List.of() : List.of(menu.accessPermissionCode()),
					menu.routePath(), menu.accessPermissionCode(), menu.operations()))
			.toList();
	}

}
