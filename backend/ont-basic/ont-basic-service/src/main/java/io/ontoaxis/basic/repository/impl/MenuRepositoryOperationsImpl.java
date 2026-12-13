package io.ontoaxis.basic.repository.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysMenu;
import io.ontoaxis.basic.entity.SysMenuOperation;
import io.ontoaxis.basic.entity.SysMenuRoute;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.MenuRepository;
import io.ontoaxis.basic.repository.MenuRepositoryOperations;
import io.ontoaxis.core.dto.MenuOperationBindingDTO;
import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.ResourceLockOperations;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护菜单树与页面操作绑定，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class MenuRepositoryOperationsImpl implements MenuRepositoryOperations {

	private static final String MENU_TREE_LOCK_KEY = "menu:tree";

	private final ResourceLockOperations resourceLockOperations;

	/**
	 * 复用Spring管理的共享实体工厂，不创建独立数据源。
	 * @param resourceLockOperations 统一资源行锁技术仓储
	 */
	public MenuRepositoryOperationsImpl(ResourceLockOperations resourceLockOperations) {
		this.resourceLockOperations = resourceLockOperations;
	}

	private Optional<EntityManager> entityManager = Optional.empty();

	private ObjectProvider<MenuRepository> repositoryProvider;

	private ApplicationEventPublisher eventPublisher;

	/**
	 * @param factory 可缺省的 Spring JPA 实体工厂
	 * @param repositoryProvider Spring Data 仓储，调用时获取以避免片段装配循环
	 * @param eventPublisher 基础模块审计事件发布器
	 */
	@Autowired
	void configureJpa(Optional<EntityManagerFactory> factory, ObjectProvider<MenuRepository> repositoryProvider,
			ApplicationEventPublisher eventPublisher) {
		this.entityManager = factory.map(SharedEntityManagerCreator::createSharedEntityManager);
		this.repositoryProvider = repositoryProvider;
		this.eventPublisher = eventPublisher;
	}

	/**
	 * @return 基础模块使用的实体仓储
	 */
	private MenuRepository entities() {
		entityManager();
		return this.repositoryProvider.getObject();
	}

	private EntityManager entityManager() {
		return this.entityManager
			.orElseThrow(() -> new BusinessException(503, "MENU_UNAVAILABLE", "菜单服务暂不可用，请配置业务数据库"));
	}

	@Override
	public void lockTree() {
		this.resourceLockOperations.lockResource(MENU_TREE_LOCK_KEY);
	}

	@Override
	public List<MenuDTO> findMenus() {
		var rows = entities().findFirst501ByOrderBySortOrderAscIdAsc();
		if (rows.size() > 500)
			throw new BusinessException(503, "MENU_LIMIT", "菜单配置超过读取上限");
		return loadMenuBindings(rows.stream().map(this::snapshot).toList());
	}

	@Override
	public Optional<MenuDTO> findMenuById(String id) {
		return entities().findById(validateMenuId(id))
			.map(menu -> loadMenuBindings(List.of(snapshot(menu))).getFirst());
	}

	/**
	 * 批量读取绑定，避免实体懒加载和逐菜单查询；每次操作只需要固定数量的查询。
	 * @param menus 已过滤菜单实体
	 * @return 不可变完整菜单快照
	 */
	private List<MenuDTO> loadMenuBindings(List<MenuDTO> menus) {
		if (menus.isEmpty())
			return List.of();
		var ids = menus.stream().map(MenuDTO::id).toList();
		var routes = entityManager()
			.createQuery("select r from SysMenuRoute r where r.menuId in :ids", SysMenuRoute.class)
			.setParameter("ids", ids)
			.getResultList()
			.stream()
			.collect(Collectors.toMap(SysMenuRoute::getMenuId, java.util.function.Function.identity()));
		var rows = entityManager().createQuery(
				"select m.menuId,m.operationTypeId,t.code,m.name,m.permissionCode,m.enabled,m.sortOrder from SysMenuOperation m join SysOperationType t on t.id=m.operationTypeId where m.menuId in :ids order by m.sortOrder,t.code",
				Object[].class)
			.setParameter("ids", ids)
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
		var row = entity(menu, null);
		metadata.applyRecordActor(row, true);
		var saved = entities().saveAndFlush(row);
		row.setVersion(saved.getVersion());
		var after = snapshot(row);
		replaceBindings(after);
		SystemAuditEvents.publish(this.eventPublisher, SysMenu.class, null, after,
				changeMetadata(after, "CREATE", metadata));
	}

	@Override
	public boolean update(MenuDTO menu, int expectedVersion, WriteMetadataDTO metadata) {
		var before = findMenuById(menu.id()).orElse(null);
		if (before == null || before.version() != expectedVersion)
			return false;
		var row = entity(menu, expectedVersion);
		metadata.applyRecordActor(row, false);
		var saved = entities().saveAndFlush(row);
		// 关联单独变化时，也要推进菜单聚合版本。
		if (saved.getVersion() == expectedVersion)
			entityManager().lock(saved, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
		row.setVersion(saved.getVersion());
		var after = snapshot(row);
		replaceBindings(after);
		SystemAuditEvents.publish(this.eventPublisher, SysMenu.class, before, after,
				changeMetadata(after, "UPDATE", metadata));
		return true;
	}

	@Override
	public boolean deleteMenu(String id, WriteMetadataDTO metadata) {
		var before = findMenuById(id).orElse(null);
		if (before == null)
			return false;
		entities().deleteById(id);
		SystemAuditEvents.publish(this.eventPublisher, SysMenu.class, before, null,
				changeMetadata(before, "DELETE", metadata));
		return true;
	}

	/**
	 * @param id 外部菜单标识
	 * @return 已校验的菜单标识
	 */
	private String validateMenuId(String id) {
		if (id == null || id.isBlank() || id.length() > 36)
			throw new BusinessException(400, "INVALID_ID", "菜单标识无效");
		return id;
	}

	/**
	 * @param row 菜单实体
	 * @return 菜单快照
	 */
	private MenuDTO snapshot(SysMenu row) {
		return new MenuDTO(row.getId(), row.getParentId(), MenuType.valueOf(row.getMenuType()), row.getName(),
				row.getIcon(), row.getSortOrder(), row.getEnabled(), row.getEntryCode(), row.getVersion(),
				row.getRoutePath(), row.getAccessPermissionCode(), row.getOperations());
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
		entityManager().flush();
		entityManager().createQuery("delete from SysMenuOperation m where m.menuId=:id")
			.setParameter("id", menu.id())
			.executeUpdate();
		entityManager().clear();
		entityManager().flush();
		entityManager().createQuery("delete from SysMenuRoute r where r.menuId=:id")
			.setParameter("id", menu.id())
			.executeUpdate();
		entityManager().clear();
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
			row.setOperationTypeId(UuidIdentifier.normalize(operation.operationTypeId()));
			row.setName(operation.name());
			row.setPermissionCode(operation.permissionCode());
			row.setEnabled(operation.enabled());
			row.setSortOrder(operation.sortOrder());
			entityManager().persist(row);
		}
		entityManager().flush();
	}

}
