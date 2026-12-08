package io.ontoaxis.system.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.platform.audit.OperationAuditEvent;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.dto.MenuOperationBindingDTO;
import io.ontoaxis.platform.enums.MenuType;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.dto.MenuCommandDTO;
import io.ontoaxis.system.dto.MenuOperationDTO;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.MenuModel;
import io.ontoaxis.system.model.OperationTypeModel;
import io.ontoaxis.system.repository.MenuRepository;
import io.ontoaxis.system.repository.OperationTypeRepository;
import io.ontoaxis.system.repository.PermissionRepository;
import io.ontoaxis.system.service.MenuService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.transaction.annotation.Transactional;

/**
 * 维护菜单树、站内页面路由及操作类型关联，保障版本与引用一致性。
 * <p>
 * 写用例锁定菜单树状态行维护整树约束；整树校验与版本更新、审计处于同一事务。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultMenuService implements MenuService {

	private static final Logger logger = LoggerFactory.getLogger(DefaultMenuService.class);

	private final MenuRepository menuRepository;

	private final CapabilityRegistry capabilityRegistry;

	private final OperationAuditService operationAuditService;

	private final OperationTypeRepository operationTypeRepository;

	private final PermissionRepository permissionRepository;

	/**
	 * 创建菜单用例。
	 * @param menuRepository 菜单仓储
	 * @param authorizationService 权限能力
	 * @param capabilityRegistry 可信入口目录
	 * @param operationAuditService 同事务统一审计能力
	 * @param operationTypeRepository 类型事实仓储
	 * @param permissionRepository 已启用权限事实
	 */
	public DefaultMenuService(MenuRepository menuRepository, CapabilityRegistry capabilityRegistry,
			OperationAuditService operationAuditService, OperationTypeRepository operationTypeRepository,
			PermissionRepository permissionRepository) {
		this.menuRepository = menuRepository;
		this.capabilityRegistry = capabilityRegistry;
		this.operationAuditService = operationAuditService;
		this.operationTypeRepository = operationTypeRepository;
		this.permissionRepository = permissionRepository;

	}

	/**
	 * 查询全量管理配置。
	 * @return 全部菜单
	 */
	public List<MenuModel> listMenus() {
		return this.menuRepository.findAll();
	}

	@Override
	public java.util.List<io.ontoaxis.platform.capability.PermissionDefinition> findPermissionOptions() {
		java.util.List<io.ontoaxis.platform.capability.PermissionDefinition> definitions = this.capabilityRegistry
			.permissions();
		Set<String> enabled = new HashSet<>(this.permissionRepository.findEnabledPermissionCodes(
				definitions.stream().map(io.ontoaxis.platform.capability.PermissionDefinition::code).toList()));
		return definitions.stream().filter(definition -> enabled.contains(definition.code())).toList();
	}

	/**
	 * 新增菜单并审计。
	 * @param command 菜单配置
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新菜单
	 */
	@Transactional
	public MenuModel create(MenuCommandDTO command, WriteMetadataDTO metadata) {
		lockForWrite();
		MenuModel menu = candidate(UUID.randomUUID().toString(), command, 0, null);
		List<MenuModel> menus = new ArrayList<>(this.menuRepository.findAll());
		menus.add(menu);
		validateTree(menus);
		this.menuRepository.insert(menu);
		recordMenuAudit("CREATE", null, menu, metadata);
		logger.info("菜单已创建 menuId={} version={}", menu.id(), menu.version());
		return menu;
	}

	/**
	 * 替换菜单并校验预期版本。
	 * @param id 菜单标识
	 * @param command 完整配置和预期版本
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新版本菜单
	 */
	@Transactional
	public MenuModel update(String id, MenuCommandDTO command, WriteMetadataDTO metadata) {
		lockForWrite();
		List<MenuModel> menus = new ArrayList<>(this.menuRepository.findAll());
		MenuModel before = findMenu(menus, id);
		metadata.verifyVersion(before.version());
		checkVersion(command.version(), before);
		MenuModel after = candidate(id, command, Math.addExact(before.version(), 1), before);
		menus.remove(before);
		menus.add(after);
		validateTree(menus);
		if (!this.menuRepository.update(after, command.version())) {
			throw conflict("菜单已被其他操作修改");
		}
		recordMenuAudit("UPDATE", before, after, metadata);
		logger.info("菜单已更新 menuId={} version={}", after.id(), after.version());
		return after;
	}

	/**
	 * 删除无子项菜单。
	 * @param id 菜单标识
	 * @param metadata 服务端审计身份及目标版本前置条件
	 */
	@Transactional
	public void delete(String id, WriteMetadataDTO metadata) {
		lockForWrite();
		List<MenuModel> menus = this.menuRepository.findAll();
		MenuModel before = findMenu(menus, id);
		metadata.verifyVersion(before.version());
		if (menus.stream().anyMatch(menu -> id.equals(menu.parentId()))) {
			throw conflict("请先移除子菜单");
		}
		if (!this.menuRepository.delete(id)) {
			throw conflict("菜单已被其他操作修改");
		}
		recordMenuAudit("DELETE", before, null, metadata);
		logger.info("菜单已删除 menuId={} version={}", before.id(), before.version());
	}

	/**
	 * 在完整菜单写用例内锁定菜单树，维护容量及环路约束。
	 */
	private void lockForWrite() {
		this.menuRepository.lockTree();
	}

	/**
	 * 记录菜单白名单字段，稳定主体来自服务端验证后的OIDC用户。
	 * @param operation 操作编码
	 * @param before 变更前菜单，新增时为空
	 * @param after 变更后菜单，删除时为空
	 * @param metadata 服务端审计身份及目标版本前置条件
	 */
	private void recordMenuAudit(String operation, MenuModel before, MenuModel after, WriteMetadataDTO metadata) {
		MenuModel resource = after == null ? before : after;
		AuthenticatedIdentity actor = metadata.actor();
		this.operationAuditService.recordOperation(new OperationAuditEvent("MENU", resource.id(), operation, actor,
				"菜单" + operation + "：" + resource.name(), snapshot(before), snapshot(after), null,
				(long) resource.version()));
	}

	/**
	 * 提取九个菜单业务字段，使用可含null值的Map保留根目录及目录入口的空值语义。
	 * @param menu 菜单配置，缺少时为空
	 * @return 白名单快照
	 */
	private Map<String, Object> snapshot(MenuModel menu) {
		if (menu == null) {
			return null;
		}
		Map<String, Object> state = new HashMap<>();
		state.put("id", menu.id());
		state.put("parentId", menu.parentId());
		state.put("menuType", menu.menuType());
		state.put("name", menu.name());
		state.put("icon", menu.icon());
		state.put("sortOrder", menu.sortOrder());
		state.put("enabled", menu.enabled());
		state.put("entryCode", menu.entryCode());
		state.put("version", menu.version());
		state.put("routePath", menu.routePath());
		state.put("accessPermissionCode", menu.accessPermissionCode());
		state.put("operations", menu.operations());
		return state;
	}

	/**
	 * 校验完整输入。
	 * @param id 标识
	 * @param command 输入
	 * @param version 新版本
	 * @param before 可空旧配置，用于保留原停用类型引用
	 * @return 不可变配置
	 */
	private MenuModel candidate(String id, MenuCommandDTO command, int version, MenuModel before) {
		if (command == null || command.name() == null || command.name().isBlank() || command.name().length() > 80
				|| command.sortOrder() == null || command.sortOrder() < 0 || command.sortOrder() > 100000
				|| command.enabled() == null || !MenuIconCatalog.supports(command.icon())
				|| command.menuType() == null) {
			throw invalid("菜单名称、类型、图标及状态必须有效");
		}
		if (command.parentId() != null && (command.parentId().isBlank() || command.parentId().length() > 36)) {
			throw invalid("父目录标识无效");
		}
		if ((command.menuType().canContainChildren()) && command.entryCode() != null) {
			throw invalid("目录不能绑定入口");
		}

		if ((command.menuType().canContainChildren()) && (command.routePath() != null
				|| command.accessPermissionCode() != null || !command.operations().isEmpty())) {
			throw invalid("目录不能配置页面路由或功能操作");
		}
		if ((command.menuType() == MenuType.PAGE)) {
			if (!validRoute(command.routePath())) {
				throw invalid("请输入合法站内绝对路由，不含协议、参数或路径跳转");
			}
			if (command.accessPermissionCode() == null || !command.accessPermissionCode().endsWith(":read")) {
				throw invalid("页面必须选择已注册的读取权限");
			}
		}
		List<MenuOperationBindingDTO> operations = validateOperations(command, before);
		Set<String> permissions = new HashSet<>();
		if (command.accessPermissionCode() != null) {
			permissions.add(command.accessPermissionCode());
		}
		operations.forEach(operation -> permissions.add(operation.permissionCode()));
		Set<String> declared = this.capabilityRegistry.permissions()
			.stream()
			.map(io.ontoaxis.platform.capability.PermissionDefinition::code)
			.collect(java.util.stream.Collectors.toSet());
		if (!declared.containsAll(permissions)
				|| !new HashSet<>(this.permissionRepository.findEnabledPermissionCodes(new ArrayList<>(permissions)))
					.containsAll(permissions)) {
			throw invalid("菜单绑定必须选择已注册且启用的权限");
		}

		// 约束当前命令，允许旧版本的多个根页面逐个归入应用，不因其他旧记录阻塞整理。
		if (command.menuType() == MenuType.APPLICATION && command.parentId() != null) {
			throw invalid("应用必须作为根节点，不能设置父菜单");
		}
		if (command.menuType() != MenuType.APPLICATION && command.parentId() == null) {
			throw invalid("目录和页面必须放在应用或目录内");
		}
		return new MenuModel(id, command.parentId(), command.menuType(), command.name().strip(), command.icon(),
				command.sortOrder(), command.enabled(), command.entryCode(), version, command.routePath(),
				command.accessPermissionCode(), operations);
	}

	/**
	 * 验证站内路径，不维护前端路由实现清单。
	 * @param route 路由
	 * @return 是否安全站内绝对路径
	 */
	private boolean validRoute(String route) {
		return io.ontoaxis.platform.web.InternalRoutePathUtils.isValid(route);
	}

	/**
	 * 解析类型事实并验证新增引用；停用类型的原菜单引用仍可保留。
	 * @param command 当前输入
	 * @param before 可空旧菜单
	 * @return 类型语义已解析的操作
	 */
	private List<MenuOperationBindingDTO> validateOperations(MenuCommandDTO command, MenuModel before) {
		if (command.operations().size() > 50) {
			throw invalid("每个菜单最多配置50个操作");
		}
		Set<String> previous = before == null ? Set.of()
				: before.operations()
					.stream()
					.map(MenuOperationBindingDTO::operationTypeId)
					.collect(java.util.stream.Collectors.toSet());
		Set<String> seen = new HashSet<>();
		List<MenuOperationBindingDTO> result = new ArrayList<>();
		for (MenuOperationDTO input : command.operations()) {
			if (input == null || input.operationTypeId() == null) {
				throw invalid("操作类型标识不正确");
			}
			String typeId;
			try {
				typeId = UUID.fromString(input.operationTypeId()).toString();
			}
			catch (RuntimeException exception) {
				throw invalid("操作类型标识不正确");
			}
			if (!seen.add(typeId)) {
				throw invalid("同一菜单不能重复配置操作类型");
			}
		}
		Map<String, OperationTypeModel> types = this.operationTypeRepository.findByIds(seen);
		for (MenuOperationDTO input : command.operations()) {
			OperationTypeModel type = types.get(UUID.fromString(input.operationTypeId()).toString());
			if (type == null) {
				throw invalid("操作类型不存在");
			}
			if (!type.enabled() && !previous.contains(type.id())) {
				throw invalid("停用操作类型不能新增引用");
			}
			if (input.name() == null || input.name().isBlank() || input.name().length() > 80
					|| input.permissionCode() == null || input.permissionCode().isBlank()
					|| input.permissionCode().length() > 128 || input.enabled() == null || input.sortOrder() == null
					|| input.sortOrder() < 0 || input.sortOrder() > 100000) {
				throw invalid("菜单操作名称、权限或状态不正确");
			}
			result.add(new MenuOperationBindingDTO(type.id(), type.code(), input.name().strip(), input.permissionCode(),
					input.enabled(), input.sortOrder()));
		}
		return result.stream()
			.sorted(java.util.Comparator.comparingInt(MenuOperationBindingDTO::sortOrder)
				.thenComparing(MenuOperationBindingDTO::operationCode))
			.toList();
	}

	/**
	 * 校验整棵树，移动子树时也检查后代深度。
	 * @param menus 候选树
	 */
	private void validateTree(List<MenuModel> menus) {
		if (menus.size() > 500) {
			throw invalid("菜单最多允许500项");
		}
		Map<String, MenuModel> byId = new HashMap<>();
		Set<String> routePaths = new HashSet<>();
		for (MenuModel menu : menus) {
			byId.put(menu.id(), menu);
			if (menu.routePath() != null && !routePaths.add(menu.routePath())) {
				throw conflict("页面路由已被其他菜单使用");
			}
		}
		for (MenuModel menu : menus) {
			Set<String> visited = new HashSet<>();
			MenuModel cursor = menu;
			while (cursor != null) {
				if (!visited.add(cursor.id())) {
					throw invalid("菜单不能循环引用");
				}
				if (visited.size() > 8) {
					throw invalid("菜单最多允许8层");
				}
				if (cursor.parentId() == null) {
					break;
				}
				cursor = byId.get(cursor.parentId());
				if (cursor == null || !(cursor.menuType().canContainChildren())) {
					throw invalid("父菜单必须是有效目录");
				}
			}
		}
	}

	/**
	 * 查找已存在菜单。
	 * @param menus 菜单集
	 * @param id 标识
	 * @return 菜单
	 */
	private MenuModel findMenu(List<MenuModel> menus, String id) {
		return menus.stream()
			.filter(menu -> menu.id().equals(id))
			.findFirst()
			.orElseThrow(() -> new BusinessException(404, "MENU_NOT_FOUND", "菜单不存在"));
	}

	/**
	 * 校验并发版本。
	 * @param version 请求版本
	 * @param menu 已存菜单
	 */
	private void checkVersion(Integer version, MenuModel menu) {
		if (version == null || version < 0) {
			throw invalid("请提供有效菜单版本");
		}
		if (version != menu.version()) {
			throw conflict("菜单已被其他操作修改，请刷新");
		}
	}

	/**
	 * 创建输入异常。
	 * @param message 提示
	 * @return 业务异常
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(400, "INVALID_MENU", message);
	}

	/**
	 * 创建冲突异常。
	 * @param message 提示
	 * @return 业务异常
	 */
	private BusinessException conflict(String message) {
		return new BusinessException(409, "MENU_CONFLICT", message);
	}

}
