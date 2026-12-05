package io.ontoaxis.system.repository;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.platform.persistence.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.service.Menu;
import org.jooq.DSLContext;
import org.jooq.Record;

import static io.ontoaxis.system.jooq.Tables.ONT_MENU;
import static io.ontoaxis.system.jooq.Tables.ONT_MENU_WRITE_LOCK;

/**
 * 使用生成表对象维护菜单和全局写锁，复用公共数据库上下文管理。
 *
 * @see AbstractJooqRepository
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqMenuRepository extends AbstractJooqRepository implements MenuRepository {

	/**
	 * 创建菜单仓储。
	 * @param dslContext 事务中的数据库上下文
	 */
	public JooqMenuRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(503, "MENU_UNAVAILABLE", "菜单服务暂不可用，请配置业务数据库"));
	}

	/**
	 * 获取全局菜单写锁，状态丢失时失败关闭。
	 */
	public void lockTree() {
		if (requireDslContext().select(ONT_MENU_WRITE_LOCK.ID)
			.from(ONT_MENU_WRITE_LOCK)
			.where(ONT_MENU_WRITE_LOCK.ID.eq((short) 1))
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
		return requireDslContext().selectFrom(ONT_MENU).orderBy(ONT_MENU.SORT_ORDER, ONT_MENU.ID).fetch(this::mapMenu);
	}

	/**
	 * 新增菜单。
	 * @param menu 完整菜单
	 */
	public void insert(Menu menu) {
		requireDslContext().insertInto(ONT_MENU)
			.set(ONT_MENU.ID, menu.id())
			.set(ONT_MENU.PARENT_ID, menu.parentId())
			.set(ONT_MENU.KIND, menu.kind())
			.set(ONT_MENU.NAME, menu.name())
			.set(ONT_MENU.ICON, menu.icon())
			.set(ONT_MENU.SORT_ORDER, menu.sortOrder())
			.set(ONT_MENU.ENABLED, menu.enabled())
			.set(ONT_MENU.ENTRY_CODE, menu.entryCode())
			.set(ONT_MENU.VERSION, menu.version())
			.execute();
	}

	/**
	 * 按预期版本更新。
	 * @param menu 新菜单
	 * @param expectedVersion 预期版本
	 * @return 是否成功
	 */
	public boolean update(Menu menu, int expectedVersion) {
		return requireDslContext().update(ONT_MENU)
			.set(ONT_MENU.PARENT_ID, menu.parentId())
			.set(ONT_MENU.KIND, menu.kind())
			.set(ONT_MENU.NAME, menu.name())
			.set(ONT_MENU.ICON, menu.icon())
			.set(ONT_MENU.SORT_ORDER, menu.sortOrder())
			.set(ONT_MENU.ENABLED, menu.enabled())
			.set(ONT_MENU.ENTRY_CODE, menu.entryCode())
			.set(ONT_MENU.VERSION, menu.version())
			.where(ONT_MENU.ID.eq(menu.id()).and(ONT_MENU.VERSION.eq(expectedVersion)))
			.execute() == 1;
	}

	/**
	 * 按标识删除。
	 * @param id 菜单标识
	 * @return 是否成功
	 */
	public boolean delete(String id) {
		return requireDslContext().deleteFrom(ONT_MENU).where(ONT_MENU.ID.eq(id)).execute() == 1;
	}

	/**
	 * 转换持久化结果。
	 * @param record 查询记录
	 * @return 菜单
	 */
	private Menu mapMenu(Record record) {
		return new Menu(record.get(ONT_MENU.ID), record.get(ONT_MENU.PARENT_ID), record.get(ONT_MENU.KIND),
				record.get(ONT_MENU.NAME), record.get(ONT_MENU.ICON), record.get(ONT_MENU.SORT_ORDER),
				record.get(ONT_MENU.ENABLED), record.get(ONT_MENU.ENTRY_CODE), record.get(ONT_MENU.VERSION));
	}

}
