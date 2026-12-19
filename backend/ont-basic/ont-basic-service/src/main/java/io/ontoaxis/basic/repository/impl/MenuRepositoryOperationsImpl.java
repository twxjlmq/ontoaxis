package io.ontoaxis.basic.repository.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;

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
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.ResourceLockOperations;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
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

	private final Optional<EntityManager> entityManager;

	private final ResourceLockOperations resourceLockOperations;

	private final ObjectProvider<MenuRepository> repositoryProvider;

	private final ApplicationEventPublisher eventPublisher;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 * @param resourceLockOperations 菜单树并发控制
	 * @param repositoryProvider 延迟获取当前片段所属的 Spring Data 仓储，避免循环依赖
	 * @param eventPublisher 实体变更及审计事件发布器
	 */
	public MenuRepositoryOperationsImpl(Optional<EntityManager> entityManager,
			ResourceLockOperations resourceLockOperations, ObjectProvider<MenuRepository> repositoryProvider,
			ApplicationEventPublisher eventPublisher) {
		this.entityManager = entityManager;
		this.resourceLockOperations = resourceLockOperations;
		this.repositoryProvider = repositoryProvider;
		this.eventPublisher = eventPublisher;
	}

	/**
	 * @return 基础模块使用的实体仓储
	 */
	private MenuRepository requireRepository() {
		requireEntityManager();
		return this.repositoryProvider.getObject();
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager
			.orElseThrow(() -> new BusinessException(503, "MENU_UNAVAILABLE", "菜单服务暂不可用，请配置业务数据库"));
	}

	@Override
	public void lockTree() {
		this.resourceLockOperations.lockResource(MENU_TREE_LOCK_KEY);
	}

	@Override
	public List<MenuDTO> findMenus() {
		var rows = requireRepository().findFirst501ByOrderBySortOrderAscIdAsc();
		if (rows.size() > 500)
			throw new BusinessException(503, "MENU_LIMIT", "菜单配置超过读取上限");
		return loadMenuBindings(rows.stream().map(this::snapshot).toList());
	}

	@Override
	public Optional<MenuDTO> findMenuById(String id) {
		return requireRepository().findById(validateMenuId(id))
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
		var routes = requireEntityManager()
			.createQuery("select r from SysMenuRoute r where r.menuId in :ids", SysMenuRoute.class)
			.setParameter("ids", ids)
			.getResultList()
			.stream()
			.collect(Collectors.toMap(SysMenuRoute::getMenuId, java.util.function.Function.identity()));
		var rows = requireEntityManager().createQuery(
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
					menu.icon(), menu.sortOrder(), menu.enabled(), route == null ? null : route.getRoutePath(),
					route == null ? null : route.getAccessPermissionCode(),
					operations.getOrDefault(menu.id(), List.of()), menu.audit());
		}).toList();
	}

	@Override
	public MenuDTO insert(MenuDTO menu, WriteMetadataDTO metadata) {
		SysMenu row = new SysMenu();
		row.setId(menu.id());
		applyMenuFields(row, menu);
		metadata.applyRecordActor(row, true);
		SysMenu saved = requireRepository().saveAndFlush(row);
		MenuDTO after = snapshot(saved, menu);
		replaceBindings(after);
		SystemAuditEvents.publish(this.eventPublisher, SysMenu.class, null, after,
				changeMetadata(after, "CREATE", metadata));
		return after;
	}

	@Override
	public Optional<MenuDTO> update(MenuDTO menu, WriteMetadataDTO metadata) {
		SysMenu row = requireRepository().findById(validateMenuId(menu.id())).orElse(null);
		if (row == null)
			return Optional.empty();
		MenuDTO before = loadMenuBindings(List.of(snapshot(row))).getFirst();
		applyMenuFields(row, menu);
		// 路由或操作绑定单独变更时，菜单主表也必须记录本次修改。
		row.setUpdateTime(LocalDateTime.now());
		metadata.applyRecordActor(row, false);
		SysMenu saved = requireRepository().saveAndFlush(row);
		MenuDTO after = snapshot(saved, menu);
		replaceBindings(after);
		SystemAuditEvents.publish(this.eventPublisher, SysMenu.class, before, after,
				changeMetadata(after, "UPDATE", metadata));
		return Optional.of(after);
	}

	@Override
	public boolean deleteMenu(String id, WriteMetadataDTO metadata) {
		var before = findMenuById(id).orElse(null);
		if (before == null)
			return false;
		requireRepository().deleteById(id);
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
				row.getIcon(), row.getSortOrder(), row.getEnabled(), row.getRoutePath(), row.getAccessPermissionCode(),
				row.getOperations(), RecordAuditDTO.from(row));
	}

	/**
	 * @param row 待保存菜单
	 * @param menu 完整业务快照
	 */
	private void applyMenuFields(SysMenu row, MenuDTO menu) {
		row.setParentId(menu.parentId());
		row.setMenuType(menu.menuType().name());
		row.setName(menu.name());
		row.setIcon(menu.icon());
		row.setSortOrder(menu.sortOrder());
		row.setEnabled(menu.enabled());
	}

	/**
	 * @param row 持久化后的主表
	 * @param menu 菜单绑定由其他表维护，不能从合并后的临时属性恢复
	 * @return 含最新审计信息和完整绑定的业务快照
	 */
	private MenuDTO snapshot(SysMenu row, MenuDTO menu) {
		row.setRoutePath(menu.routePath());
		row.setAccessPermissionCode(menu.accessPermissionCode());
		row.setOperations(menu.operations());
		return snapshot(row);
	}

	/**
	 * @param menu 资源快照
	 * @param operation 业务操作
	 * @param metadata 可信来源
	 * @return 事件来源
	 */
	private DataChangeMetadataDTO changeMetadata(MenuDTO menu, String operation, WriteMetadataDTO metadata) {
		return new DataChangeMetadataDTO("MENU", menu.id(), operation, metadata == null ? null : metadata.actor(), null,
				null, Map.of());
	}

	/**
	 * @param menu 调用方菜单树事务中整体替换路由与操作绑定。
	 */
	private void replaceBindings(MenuDTO menu) {
		requireEntityManager().flush();
		requireEntityManager().createQuery("delete from SysMenuOperation m where m.menuId=:id")
			.setParameter("id", menu.id())
			.executeUpdate();
		requireEntityManager().clear();
		requireEntityManager().flush();
		requireEntityManager().createQuery("delete from SysMenuRoute r where r.menuId=:id")
			.setParameter("id", menu.id())
			.executeUpdate();
		requireEntityManager().clear();
		if (menu.routePath() != null) {
			var route = new SysMenuRoute();
			route.setMenuId(menu.id());
			route.setRoutePath(menu.routePath());
			route.setAccessPermissionCode(menu.accessPermissionCode());
			requireEntityManager().persist(route);
		}
		for (var operation : menu.operations()) {
			var row = new SysMenuOperation();
			row.setMenuId(menu.id());
			row.setOperationTypeId(UuidIdentifier.normalize(operation.operationTypeId()));
			row.setName(operation.name());
			row.setPermissionCode(operation.permissionCode());
			row.setEnabled(operation.enabled());
			row.setSortOrder(operation.sortOrder());
			requireEntityManager().persist(row);
		}
		requireEntityManager().flush();
	}

}
