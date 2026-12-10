package io.ontoaxis.basic.repository.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import io.ontoaxis.core.dto.DataChangeMetadataDTO;
import io.ontoaxis.core.dto.MenuOperationBindingDTO;
import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.core.repository.jpa.AbstractJpaRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.basic.entity.SysMenuOperation;
import io.ontoaxis.basic.entity.SysMenu;
import io.ontoaxis.basic.entity.SysMenuRoute;
import io.ontoaxis.core.repository.ResourceLockOperations;
import io.ontoaxis.basic.repository.MenuRepository;

import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护菜单树与页面操作绑定，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @see AbstractJpaRepository
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository("menuRepository")
public class JpaMenuRepository extends AbstractJpaRepository<SysMenu> implements MenuRepository {

	private static final String MENU_TREE_LOCK_KEY = "menu:tree";

	private final ResourceLockOperations resourceLockOperations;

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 * @param resourceLockOperations 统一资源行锁技术仓储
	 */
	public JpaMenuRepository(ResourceLockOperations resourceLockOperations) {
		super(() -> new BusinessException(503, "MENU_UNAVAILABLE", "菜单服务暂不可用，请配置业务数据库"));
		this.resourceLockOperations = resourceLockOperations;
	}

	@Override
	public void lockTree() {
		this.resourceLockOperations.lockResource(MENU_TREE_LOCK_KEY);
	}

	@Override
	public List<MenuDTO> findMenus() {
		var rows = query("select m from SysMenu m order by m.sortOrder,m.id", SysMenu.class).setMaxResults(501)
			.getResultList();
		if (rows.size() > 500)
			throw new BusinessException(503, "MENU_LIMIT", "菜单配置超过读取上限");
		return loadBindings(rows.stream().map(this::snapshot).toList());
	}

	@Override
	public Optional<MenuDTO> findMenuById(String id) {
		return entities().findById(id).map(menu -> loadBindings(List.of(snapshot(menu))).getFirst());
	}

	/**
	 * 批量读取绑定，避免实体懒加载和逐菜单查询；每次操作只需要固定数量的查询。
	 * @param menus 已过滤菜单实体
	 * @return 不可变完整菜单快照
	 */
	private List<MenuDTO> loadBindings(List<MenuDTO> menus) {
		if (menus.isEmpty())
			return List.of();
		var ids = menus.stream().map(MenuDTO::id).toList();
		var routes = query("select r from SysMenuRoute r where r.menuId in :ids", SysMenuRoute.class, "ids", ids)
			.getResultList()
			.stream()
			.collect(Collectors.toMap(SysMenuRoute::getMenuId, java.util.function.Function.identity()));
		var rows = query(
				"select m.menuId,m.operationTypeId,t.code,m.name,m.permissionCode,m.enabled,m.sortOrder from SysMenuOperation m join SysOperationType t on t.id=m.operationTypeId where m.menuId in :ids order by m.sortOrder,t.code",
				Object[].class, "ids", ids)
			.setMaxResults(25001)
			.getResultList();
		if (rows.size() > 25000)
			throw new BusinessException(503, "MENU_OPERATION_LIMIT", "菜单操作配置超过读取上限");
		Map<String, List<MenuOperationBindingDTO>> operations = new HashMap<>();
		for (var row : rows)
			operations.computeIfAbsent((String) row[0], key -> new ArrayList<>())
				.add(new MenuOperationBindingDTO(row[1].toString(), (String) row[2], (String) row[3], (String) row[4],
						(Boolean) row[5], (Integer) row[6]));
		return menus.stream().map(menu -> {
			var route = routes.get(menu.id());
			return new MenuDTO(menu.id(), menu.parentId(), MenuType.valueOf(menu.menuType().name()), menu.name(),
					menu.icon(), menu.sortOrder(), menu.enabled(), menu.entryCode(), menu.version(),
					route == null ? null : route.getRoutePath(), route == null ? null : route.getAccessPermissionCode(),
					operations.getOrDefault(menu.id(), List.of()));
		}).toList();
	}

	@Override
	public void insert(MenuDTO menu, WriteMetadataDTO metadata) {
		save(entity(menu, null), changeMetadata(menu, "CREATE", metadata));
	}

	@Override
	public boolean update(MenuDTO menu, int expectedVersion, WriteMetadataDTO metadata) {
		var current = find(menu.id());
		if (current == null || current.getVersion() != expectedVersion)
			return false;
		update(entity(menu, expectedVersion), changeMetadata(menu, "UPDATE", metadata));
		return true;
	}

	@Override
	public boolean deleteMenu(String id, WriteMetadataDTO metadata) {
		var current = find(id);
		if (current == null)
			return false;
		delete(id, changeMetadata(snapshot(current), "DELETE", metadata));
		return true;
	}

	@Override
	protected String identifier(String id) {
		if (id == null || id.isBlank() || id.length() > 36)
			throw new BusinessException(400, "INVALID_ID", "菜单标识无效");
		return id;
	}

	@Override
	protected MenuDTO snapshot(SysMenu row) {
		return new MenuDTO(row.getId(), row.getParentId(), MenuType.valueOf(row.getMenuType()), row.getName(),
				row.getIcon(), row.getSortOrder(), row.getEnabled(), row.getEntryCode(), row.getVersion(),
				row.getRoutePath(), row.getAccessPermissionCode(), row.getOperations());
	}

	@Override
	protected void afterLoad(SysMenu row) {
		afterLoadAll(List.of(row));
	}

	@Override
	protected void afterLoadAll(List<SysMenu> rows) {
		var menus = loadBindings(rows.stream().map(this::snapshot).toList()).stream()
			.collect(Collectors.toMap(MenuDTO::id, java.util.function.Function.identity()));
		for (var row : rows) {
			var menu = menus.get(row.getId());
			row.setRoutePath(menu.routePath());
			row.setAccessPermissionCode(menu.accessPermissionCode());
			row.setOperations(menu.operations());
		}
	}

	@Override
	protected void afterSave(SysMenu row) {
		replaceBindings(snapshot(row));
	}

	@Override
	protected void afterUpdate(SysMenu row) {
		replaceBindings(snapshot(row));
	}

	@Override
	protected DataChangeMetadataDTO defaultMetadata(SysMenu row, String operation) {
		return changeMetadata(snapshot(row), operation, null);
	}

	/**
	 * @param menu 完整业务快照
	 * @param version 待更新版本，新增为空
	 * @return 独立实体
	 */
	private SysMenu entity(MenuDTO menu, Integer version) {
		var row = new SysMenu();
		row.setId(menu.id());
		row.setParentId(menu.parentId());
		row.setMenuType(menu.menuType().name());
		row.setName(menu.name());
		row.setIcon(menu.icon());
		row.setSortOrder(menu.sortOrder());
		row.setEnabled(menu.enabled());
		row.setEntryCode(menu.entryCode());
		row.setVersion(version);
		row.setRoutePath(menu.routePath());
		row.setAccessPermissionCode(menu.accessPermissionCode());
		row.setOperations(menu.operations());
		return row;
	}

	/**
	 * @param menu 资源快照
	 * @param operation 业务操作
	 * @param metadata 可信来源
	 * @return 事件来源
	 */
	private DataChangeMetadataDTO changeMetadata(MenuDTO menu, String operation, WriteMetadataDTO metadata) {
		return new DataChangeMetadataDTO("MENU", menu.id(), operation, metadata == null ? null : metadata.actor(), null,
				(long) menu.version(), Map.of());
	}

	/**
	 * @param menu 调用方菜单树事务中整体替换路由与操作绑定。
	 */
	private void replaceBindings(MenuDTO menu) {
		update("delete from SysMenuOperation m where m.menuId=:id", "id", menu.id());
		update("delete from SysMenuRoute r where r.menuId=:id", "id", menu.id());
		if (menu.routePath() != null) {
			var route = new SysMenuRoute();
			route.setMenuId(menu.id());
			route.setRoutePath(menu.routePath());
			route.setAccessPermissionCode(menu.accessPermissionCode());
			entityManager().persist(route);
		}
		for (var operation : menu.operations()) {
			var row = new SysMenuOperation();
			row.setMenuId(menu.id());
			row.setOperationTypeId(stringIdentifier(operation.operationTypeId()));
			row.setName(operation.name());
			row.setPermissionCode(operation.permissionCode());
			row.setEnabled(operation.enabled());
			row.setSortOrder(operation.sortOrder());
			entityManager().persist(row);
		}
		entityManager().flush();
	}

}
