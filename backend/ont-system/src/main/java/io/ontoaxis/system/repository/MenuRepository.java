package io.ontoaxis.system.repository;

import java.util.List;

import io.ontoaxis.system.service.Menu;

/**
 * 菜单树事务持久化和审计契约。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public interface MenuRepository {

	/**
	 * 获取事务内全局树锁。
	 */
	void lockTree();

	/**
	 * 按稳定顺序读取配置。
	 * @return 全部菜单
	 */
	List<Menu> findAll();

	/**
	 * 新增配置。
	 * @param menu 菜单
	 */
	void insert(Menu menu);

	/**
	 * 按版本更新。
	 * @param menu 菜单
	 * @param expectedVersion 预期版本
	 * @return 是否成功
	 */
	boolean update(Menu menu, int expectedVersion);

	/**
	 * 按版本删除。
	 * @param id 标识
	 * @param version 版本
	 * @return 是否成功
	 */
	boolean delete(String id, int version);

	/**
	 * 记录成功快照。
	 * @param before 旧配置
	 * @param after 新配置
	 * @param actor 认证主体
	 */
	void audit(Menu before, Menu after, String actor);

}
