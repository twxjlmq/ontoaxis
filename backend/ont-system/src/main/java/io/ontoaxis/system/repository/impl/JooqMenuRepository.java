package io.ontoaxis.system.repository.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.platform.dto.MenuOperationBindingDTO;
import io.ontoaxis.platform.enums.MenuType;
import io.ontoaxis.platform.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.jooq.tables.records.OntMenuOperationRecord;
import io.ontoaxis.system.model.MenuModel;
import io.ontoaxis.system.repository.MenuRepository;
import org.jooq.DSLContext;
import org.jooq.Record;

import static io.ontoaxis.system.jooq.Tables.ONT_MENU;
import static io.ontoaxis.system.jooq.Tables.ONT_MENU_OPERATION;
import static io.ontoaxis.system.jooq.Tables.ONT_MENU_ROUTE;
import static io.ontoaxis.system.jooq.Tables.ONT_MENU_WRITE_LOCK;
import static io.ontoaxis.system.jooq.Tables.ONT_OPERATION_TYPE;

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
	public List<MenuModel> findAll() {
		List<MenuModel> menus = requireDslContext().selectFrom(ONT_MENU)
			.orderBy(ONT_MENU.SORT_ORDER, ONT_MENU.ID)
			.limit(501)
			.fetch(this::mapMenu);
		if (menus.size() > 500) {
			throw new BusinessException(503, "MENU_LIMIT", "菜单配置超过读取上限");
		}
		return loadBindings(menus);
	}

	@Override
	public Optional<MenuModel> findById(String id) {
		MenuModel menu = requireDslContext().selectFrom(ONT_MENU).where(ONT_MENU.ID.eq(id)).fetchOne(this::mapMenu);
		return menu == null ? Optional.empty() : Optional.of(loadBindings(List.of(menu)).getFirst());
	}

	/**
	 * 为已过滤的菜单批量装配路由与操作绑定。
	 * @param menus 待装配的菜单
	 * @return 完整菜单配置
	 */
	private List<MenuModel> loadBindings(List<MenuModel> menus) {
		if (menus.isEmpty()) {
			return List.of();
		}
		List<String> ids = menus.stream().map(MenuModel::id).toList();
		Map<String, org.jooq.Record> routes = new HashMap<>();
		requireDslContext().selectFrom(ONT_MENU_ROUTE)
			.where(ONT_MENU_ROUTE.MENU_ID.in(ids))
			.fetch()
			.forEach(row -> routes.put(row.get(ONT_MENU_ROUTE.MENU_ID), row));
		Map<String, List<MenuOperationBindingDTO>> operations = new HashMap<>();
		List<? extends Record> rows = requireDslContext()
			.select(ONT_MENU_OPERATION.MENU_ID, ONT_MENU_OPERATION.OPERATION_TYPE_ID, ONT_OPERATION_TYPE.CODE,
					ONT_MENU_OPERATION.NAME, ONT_MENU_OPERATION.PERMISSION_CODE, ONT_MENU_OPERATION.ENABLED,
					ONT_MENU_OPERATION.SORT_ORDER)
			.from(ONT_MENU_OPERATION)
			.join(ONT_OPERATION_TYPE)
			.on(ONT_OPERATION_TYPE.ID.eq(ONT_MENU_OPERATION.OPERATION_TYPE_ID))
			.where(ONT_MENU_OPERATION.MENU_ID.in(ids))
			.orderBy(ONT_MENU_OPERATION.SORT_ORDER, ONT_OPERATION_TYPE.CODE)
			.limit(25001)
			.fetch();
		if (rows.size() > 25000) {
			throw new BusinessException(503, "MENU_OPERATION_LIMIT", "菜单操作配置超过读取上限");
		}
		for (Record row : rows) {
			operations.computeIfAbsent(row.get(ONT_MENU_OPERATION.MENU_ID), key -> new ArrayList<>())
				.add(new MenuOperationBindingDTO(row.get(ONT_MENU_OPERATION.OPERATION_TYPE_ID).toString(),
						row.get(ONT_OPERATION_TYPE.CODE), row.get(ONT_MENU_OPERATION.NAME),
						row.get(ONT_MENU_OPERATION.PERMISSION_CODE), row.get(ONT_MENU_OPERATION.ENABLED),
						row.get(ONT_MENU_OPERATION.SORT_ORDER)));
		}
		return menus.stream().map(menu -> {
			org.jooq.Record route = routes.get(menu.id());
			return new MenuModel(menu.id(), menu.parentId(), menu.menuType(), menu.name(), menu.icon(),
					menu.sortOrder(), menu.enabled(), menu.entryCode(), menu.version(),
					route == null ? null : route.get(ONT_MENU_ROUTE.ROUTE_PATH),
					route == null ? null : route.get(ONT_MENU_ROUTE.ACCESS_PERMISSION_CODE),
					operations.getOrDefault(menu.id(), List.of()));
		}).toList();
	}

	/**
	 * 新增菜单。
	 * @param menu 完整菜单
	 */
	public void insert(MenuModel menu) {
		requireDslContext().insertInto(ONT_MENU)
			.set(ONT_MENU.ID, menu.id())
			.set(ONT_MENU.PARENT_ID, menu.parentId())
			.set(ONT_MENU.MENU_TYPE, menu.menuType().name())
			.set(ONT_MENU.NAME, menu.name())
			.set(ONT_MENU.ICON, menu.icon())
			.set(ONT_MENU.SORT_ORDER, menu.sortOrder())
			.set(ONT_MENU.ENABLED, menu.enabled())
			.set(ONT_MENU.ENTRY_CODE, menu.entryCode())
			.set(ONT_MENU.VERSION, menu.version())
			.execute();
		replaceBindings(menu);
	}

	/**
	 * 按预期版本更新。
	 * @param menu 新菜单
	 * @param expectedVersion 预期版本
	 * @return 是否成功
	 */
	public boolean update(MenuModel menu, int expectedVersion) {
		boolean updated = requireDslContext().update(ONT_MENU)
			.set(ONT_MENU.PARENT_ID, menu.parentId())
			.set(ONT_MENU.MENU_TYPE, menu.menuType().name())
			.set(ONT_MENU.NAME, menu.name())
			.set(ONT_MENU.ICON, menu.icon())
			.set(ONT_MENU.SORT_ORDER, menu.sortOrder())
			.set(ONT_MENU.ENABLED, menu.enabled())
			.set(ONT_MENU.ENTRY_CODE, menu.entryCode())
			.set(ONT_MENU.VERSION, menu.version())
			.where(ONT_MENU.ID.eq(menu.id()).and(ONT_MENU.VERSION.eq(expectedVersion)))
			.execute() == 1;
		if (updated) {
			replaceBindings(menu);
		}
		return updated;
	}

	/**
	 * 按菜单整体替换路由和操作，调用方已锁树并开启同一事务。
	 * @param menu 完整配置
	 */
	private void replaceBindings(MenuModel menu) {
		requireDslContext().deleteFrom(ONT_MENU_OPERATION).where(ONT_MENU_OPERATION.MENU_ID.eq(menu.id())).execute();
		requireDslContext().deleteFrom(ONT_MENU_ROUTE).where(ONT_MENU_ROUTE.MENU_ID.eq(menu.id())).execute();
		if (menu.routePath() != null) {
			requireDslContext().insertInto(ONT_MENU_ROUTE)
				.set(ONT_MENU_ROUTE.MENU_ID, menu.id())
				.set(ONT_MENU_ROUTE.ROUTE_PATH, menu.routePath())
				.set(ONT_MENU_ROUTE.ACCESS_PERMISSION_CODE, menu.accessPermissionCode())
				.execute();
		}
		List<OntMenuOperationRecord> records = menu.operations().stream().map(operation -> {
			OntMenuOperationRecord record = requireDslContext().newRecord(ONT_MENU_OPERATION);
			record.setMenuId(menu.id());
			record.setOperationTypeId(UUID.fromString(operation.operationTypeId()));
			record.setName(operation.name());
			record.setPermissionCode(operation.permissionCode());
			record.setEnabled(operation.enabled());
			record.setSortOrder(operation.sortOrder());
			return record;
		}).toList();
		if (!records.isEmpty()) {
			requireDslContext().batchInsert(records).execute();
		}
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
	private MenuModel mapMenu(Record record) {
		return new MenuModel(record.get(ONT_MENU.ID), record.get(ONT_MENU.PARENT_ID),
				MenuType.valueOf(record.get(ONT_MENU.MENU_TYPE)), record.get(ONT_MENU.NAME), record.get(ONT_MENU.ICON),
				record.get(ONT_MENU.SORT_ORDER), record.get(ONT_MENU.ENABLED), record.get(ONT_MENU.ENTRY_CODE),
				record.get(ONT_MENU.VERSION));
	}

}
