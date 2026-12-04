package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.platform.capability.NavigationEntry;

/**
 * 菜单配置维护及当前身份导航的公开用例契约。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public interface MenuService {

	String MANAGE_PERMISSION = "system:menu:manage";

	/**
	 * 查询所有菜单，要求菜单管理权限。
	 * @return 全部配置
	 */
	List<Menu> listMenus();

	/**
	 * 查询受控入口，要求菜单管理权限。
	 * @return 入口目录
	 */
	List<NavigationEntry> listEntries();

	/**
	 * 查询当前认证主体的可见导航。
	 * @return 过滤后的扁平树
	 */
	List<Menu> navigation();

	/**
	 * 新增菜单并审计。
	 * @param command 配置
	 * @return 新菜单
	 */
	Menu create(MenuCommand command);

	/**
	 * 更新菜单并审计。
	 * @param id 标识
	 * @param command 配置和版本
	 * @return 新版本菜单
	 */
	Menu update(String id, MenuCommand command);

	/**
	 * 删除无子项菜单。
	 * @param id 标识
	 * @param version 预期版本
	 */
	void delete(String id, Integer version);

}
