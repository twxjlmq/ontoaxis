package io.ontoaxis.basic.repository;

import java.util.List;

import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.MenuDTO;

/**
 * 菜单树事务持久化和审计契约。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface MenuRepositoryOperations {

	/**
	 * 获取事务内全局树锁。
	 */
	void lockTree();

	/**
	 * 按稳定顺序读取配置。
	 * @return 全部菜单
	 */
	List<MenuDTO> findMenus();

	/**
	 * 按标识读取单个菜单及其绑定。
	 * @param id 菜单标识
	 * @return 菜单配置，不存在时为空
	 */
	java.util.Optional<MenuDTO> findMenuById(String id);

	/**
	 * 新增配置。
	 * @param menu 菜单
	 * @param metadata 可信写入元数据
	 * @return 已持久化的快照
	 */
	MenuDTO insert(MenuDTO menu, WriteMetadataDTO metadata);

	/**
	 * 更新。
	 * @param menu 菜单
	 * @param metadata 可信写入元数据
	 * @return 已持久化的快照，目标不存在时为空
	 */
	java.util.Optional<MenuDTO> update(MenuDTO menu, WriteMetadataDTO metadata);

	/**
	 * 按标识删除。
	 * @param id 标识
	 * @return 是否成功
	 */
	boolean deleteMenu(String id, WriteMetadataDTO metadata);

}
