package io.ontoaxis.system.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.service.Menu;
import org.jooq.DSLContext;
import org.jooq.Record;

import static io.ontoaxis.system.jooq.Tables.SYSTEM_MENU;
import static io.ontoaxis.system.jooq.Tables.SYSTEM_MENU_AUDIT_EVENT;
import static io.ontoaxis.system.jooq.Tables.SYSTEM_MENU_WRITE_LOCK;

/**
 * 使用生成表对象维护菜单、全局写锁和同事务审计。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class JooqMenuRepository implements MenuRepository {

	private final Optional<DSLContext> dslContext;

	/**
	 * 创建菜单仓储。
	 * @param dslContext 事务中的数据库上下文
	 */
	public JooqMenuRepository(Optional<DSLContext> dslContext) {
		this.dslContext = dslContext;
	}

	/**
	 * 获取全局菜单写锁，状态丢失时失败关闭。
	 */
	public void lockTree() {
		if (database().select(SYSTEM_MENU_WRITE_LOCK.ID)
			.from(SYSTEM_MENU_WRITE_LOCK)
			.where(SYSTEM_MENU_WRITE_LOCK.ID.eq((short) 1))
			.forUpdate()
			.fetchOne() == null) {
			throw new IllegalStateException("菜单写锁状态缺失");
		}
	}

	/**
	 * 读取全部菜单并稳定排序。
	 * @return 菜单列表
	 */
	public List<Menu> findAll() {
		return database().selectFrom(SYSTEM_MENU).orderBy(SYSTEM_MENU.SORT_ORDER, SYSTEM_MENU.ID).fetch(this::mapMenu);
	}

	/**
	 * 新增菜单。
	 * @param menu 完整菜单
	 */
	public void insert(Menu menu) {
		database().insertInto(SYSTEM_MENU)
			.set(SYSTEM_MENU.ID, menu.id())
			.set(SYSTEM_MENU.PARENT_ID, menu.parentId())
			.set(SYSTEM_MENU.KIND, menu.kind())
			.set(SYSTEM_MENU.NAME, menu.name())
			.set(SYSTEM_MENU.ICON, menu.icon())
			.set(SYSTEM_MENU.SORT_ORDER, menu.sortOrder())
			.set(SYSTEM_MENU.ENABLED, menu.enabled())
			.set(SYSTEM_MENU.ENTRY_CODE, menu.entryCode())
			.set(SYSTEM_MENU.VERSION, menu.version())
			.execute();
	}

	/**
	 * 按预期版本更新。
	 * @param menu 新菜单
	 * @param expectedVersion 预期版本
	 * @return 是否成功
	 */
	public boolean update(Menu menu, int expectedVersion) {
		return database().update(SYSTEM_MENU)
			.set(SYSTEM_MENU.PARENT_ID, menu.parentId())
			.set(SYSTEM_MENU.KIND, menu.kind())
			.set(SYSTEM_MENU.NAME, menu.name())
			.set(SYSTEM_MENU.ICON, menu.icon())
			.set(SYSTEM_MENU.SORT_ORDER, menu.sortOrder())
			.set(SYSTEM_MENU.ENABLED, menu.enabled())
			.set(SYSTEM_MENU.ENTRY_CODE, menu.entryCode())
			.set(SYSTEM_MENU.VERSION, menu.version())
			.where(SYSTEM_MENU.ID.eq(menu.id()).and(SYSTEM_MENU.VERSION.eq(expectedVersion)))
			.execute() == 1;
	}

	/**
	 * 按预期版本删除。
	 * @param id 菜单标识
	 * @param version 预期版本
	 * @return 是否成功
	 */
	public boolean delete(String id, int version) {
		return database().deleteFrom(SYSTEM_MENU)
			.where(SYSTEM_MENU.ID.eq(id).and(SYSTEM_MENU.VERSION.eq(version)))
			.execute() == 1;
	}

	/**
	 * 记录成功变更快照。
	 * @param before 旧菜单
	 * @param after 新菜单
	 * @param actor 服务端主体
	 */
	public void audit(Menu before, Menu after, String actor) {
		database().insertInto(SYSTEM_MENU_AUDIT_EVENT)
			.set(SYSTEM_MENU_AUDIT_EVENT.ID, UUID.randomUUID().toString())
			.set(SYSTEM_MENU_AUDIT_EVENT.MENU_ID, after == null ? before.id() : after.id())
			.set(SYSTEM_MENU_AUDIT_EVENT.OPERATION, before == null ? "CREATE" : after == null ? "DELETE" : "UPDATE")
			.set(SYSTEM_MENU_AUDIT_EVENT.ACTOR, actor)
			.set(SYSTEM_MENU_AUDIT_EVENT.PREVIOUS_STATE, before == null ? null : before.toString())
			.set(SYSTEM_MENU_AUDIT_EVENT.RESULTING_STATE, after == null ? null : after.toString())
			.execute();
	}

	/**
	 * 转换持久化结果。
	 * @param record 查询记录
	 * @return 菜单
	 */
	private Menu mapMenu(Record record) {
		return new Menu(record.get(SYSTEM_MENU.ID), record.get(SYSTEM_MENU.PARENT_ID), record.get(SYSTEM_MENU.KIND),
				record.get(SYSTEM_MENU.NAME), record.get(SYSTEM_MENU.ICON), record.get(SYSTEM_MENU.SORT_ORDER),
				record.get(SYSTEM_MENU.ENABLED), record.get(SYSTEM_MENU.ENTRY_CODE), record.get(SYSTEM_MENU.VERSION));
	}

	/**
	 * 获取数据库，免数据库模式失败关闭。
	 * @return 当前上下文
	 */
	private DSLContext database() {
		return this.dslContext.orElseThrow(() -> new BusinessException(503, "MENU_UNAVAILABLE", "菜单服务暂不可用，请配置业务数据库"));
	}

}
