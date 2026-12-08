package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.system.dto.AuthorizationMenuDTO;

/**
 * 提供角色管理者所需的完整菜单权限目录，不要求其拥有菜单配置权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface MenuAuthorizationService {

	/** 查询完整授权菜单。 @return 菜单及可信页面功能权限 */
	List<AuthorizationMenuDTO> findAuthorizationMenus();

}
