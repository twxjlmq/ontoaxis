package io.ontoaxis.system.integration.authorization;

import java.util.HashSet;
import java.util.Set;

import io.ontoaxis.platform.dto.PermissionResourceDTO;
import io.ontoaxis.platform.security.authorization.PermissionResourceDataProvider;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.model.MenuModel;
import io.ontoaxis.system.repository.MenuRepository;

import org.springframework.transaction.annotation.Transactional;

/**
 * 只读提供菜单当前版本与已绑定权限，不判断调用者权限或维护路由清单。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class MenuPermissionDataProvider implements PermissionResourceDataProvider {

	private final MenuRepository menuRepository;

	/**
	 * @param menuRepository 本模块只读菜单事实来源
	 */
	public MenuPermissionDataProvider(MenuRepository menuRepository) {
		this.menuRepository = menuRepository;
	}

	@Override
	public Set<String> resourceTypes() {
		return Set.of("system:menu");
	}

	@Override
	@Transactional(readOnly = true)
	public PermissionResourceDTO getResource(String resourceId) {
		MenuModel menu = this.menuRepository.findById(resourceId)
			.orElseThrow(() -> new BusinessException(404, "MENU_NOT_FOUND", "菜单不存在"));
		Set<String> codes = new HashSet<>();
		if (menu.accessPermissionCode() != null) {
			codes.add(menu.accessPermissionCode());
		}
		menu.operations().forEach(operation -> codes.add(operation.permissionCode()));
		return new PermissionResourceDTO(menu.id(), (long) menu.version(), null, null, null, false, codes, false);
	}

}
