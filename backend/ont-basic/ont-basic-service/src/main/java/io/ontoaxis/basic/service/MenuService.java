package io.ontoaxis.basic.service;

import java.util.List;

import io.ontoaxis.basic.dto.MenuCommandDTO;
import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.core.dto.PermissionResourceDTO;

/**
 * 维护系统菜单树、动态页面路由及操作关联的公开用例契约。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface MenuService {

	/**
	 * @param resourceId 菜单主键
	 * @return 菜单当前版本及绑定的权限事实，不执行权限判定
	 */
	PermissionResourceDTO getPermissionResource(String resourceId);

	/**
	 * 查询所有菜单配置；入口权限由访问模块处理。
	 * @return 全部配置
	 */
	List<MenuDTO> listMenus();

	/**
	 * 读取菜单配置可用的已注册且启用后端能力，不要求角色管理权限。
	 * @return 权限候选
	 */
	List<PermissionDefinition> findPermissionOptions();

	/**
	 * 新增菜单并审计。
	 * @param command 配置
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新菜单
	 */
	MenuDTO create(MenuCommandDTO command, WriteMetadataDTO metadata);

	/**
	 * 更新菜单并审计。
	 * @param id 标识
	 * @param command 配置和版本
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新版本菜单
	 */
	MenuDTO update(String id, MenuCommandDTO command, WriteMetadataDTO metadata);

	/**
	 * 删除无子项菜单。
	 * @param id 标识
	 * @param metadata 服务端审计身份及目标版本前置条件
	 */
	void delete(String id, WriteMetadataDTO metadata);

}
