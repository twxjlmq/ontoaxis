package io.ontoaxis.platform.security.authorization;

import java.util.List;

import io.ontoaxis.platform.dto.NavigationItemDTO;

/**
 * 提供系统菜单和已注册入口配置，不承担主体导航过滤。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface NavigationDataProvider {

	/**
	 * 读取持久菜单配置投影。
	 * @return 完整菜单配置投影
	 */
	List<NavigationItemDTO> findMenus();

}
