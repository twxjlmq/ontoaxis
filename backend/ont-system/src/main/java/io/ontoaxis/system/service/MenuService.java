package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.system.dto.MenuCommandDTO;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.MenuModel;

/**
 * 维护系统菜单树、动态页面路由及操作关联的公开用例契约。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface MenuService {

	/** 旧源码读取常量别名，编码仅为read。 */

	/**
	 * 查询所有菜单，要求菜单管理权限。
	 * @return 全部配置
	 */
	List<MenuModel> listMenus();

	/**
	 * 读取菜单配置可用的已注册且启用后端能力，不要求角色管理权限。
	 * @return 权限候选
	 */
	java.util.List<io.ontoaxis.platform.capability.PermissionDefinition> findPermissionOptions();

	/**
	 * 新增菜单并审计。
	 * @param command 配置
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新菜单
	 */
	MenuModel create(MenuCommandDTO command, WriteMetadataDTO metadata);

	/**
	 * 更新菜单并审计。
	 * @param id 标识
	 * @param command 配置和版本
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新版本菜单
	 */
	MenuModel update(String id, MenuCommandDTO command, WriteMetadataDTO metadata);

	/**
	 * 删除无子项菜单。
	 * @param id 标识
	 * @param metadata 服务端审计身份及目标版本前置条件
	 */
	void delete(String id, WriteMetadataDTO metadata);

}
