package io.ontoaxis.system.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.platform.audit.OperationAuditEvent;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.NavigationEntry;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.repository.MenuRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理菜单树并根据实时有效权限批量构建当前主体导航。
 * <p>
 * 写用例先锁定授权变更，再锁定全局菜单状态行；整树校验与版本更新、审计处于同一事务。 导航以一次实时权限快照过滤全部入口，停用父级及空目录不返回。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultMenuService implements MenuService {

	private static final Logger logger = LoggerFactory.getLogger(DefaultMenuService.class);

	private final MenuRepository menuRepository;

	private final AuthorizationService authorizationService;

	private final CapabilityRegistry capabilityRegistry;

	private final OperationAuditService operationAuditService;

	/**
	 * 创建菜单用例。
	 * @param menuRepository 菜单仓储
	 * @param authorizationService 权限能力
	 * @param capabilityRegistry 可信入口目录
	 * @param operationAuditService 同事务统一审计能力
	 */
	public DefaultMenuService(MenuRepository menuRepository, AuthorizationService authorizationService,
			CapabilityRegistry capabilityRegistry, OperationAuditService operationAuditService) {
		this.menuRepository = menuRepository;
		this.authorizationService = authorizationService;
		this.capabilityRegistry = capabilityRegistry;
		this.operationAuditService = operationAuditService;
	}

	/**
	 * 查询全量管理配置。
	 * @return 全部菜单
	 */
	@RequiresPermission(value = MANAGE_PERMISSION)
	public List<Menu> listMenus() {
		return this.menuRepository.findAll();
	}

	/**
	 * 查询可绑定的受控入口。
	 * @return 可信入口
	 */
	@RequiresPermission(value = MANAGE_PERMISSION)
	public List<NavigationEntry> listEntries() {
		return this.capabilityRegistry.entries();
	}

	/**
	 * 查询本人可见导航，读取一次权限避免逐菜单查询。
	 * @return 已过滤的扁平树
	 */
	public List<Menu> navigation() {
		Set<String> permissions = this.authorizationService.currentPermissions();
		List<Menu> menus = this.menuRepository.findAll();
		Map<String, Menu> byId = menus.stream().collect(Collectors.toMap(Menu::id, Function.identity()));
		Map<String, NavigationEntry> entries = this.capabilityRegistry.entries()
			.stream()
			.collect(Collectors.toMap(NavigationEntry::entryCode, Function.identity()));
		Set<String> visible = new HashSet<>();
		for (Menu menu : menus) {
			NavigationEntry entry = entries.get(menu.entryCode());
			if (!"ENTRY".equals(menu.kind()) || entry == null
					|| !permissions.containsAll(entry.requiredPermissions())) {
				continue;
			}
			List<String> ancestors = new ArrayList<>();
			Menu cursor = menu;
			Set<String> visited = new HashSet<>();
			boolean valid = true;
			while (cursor != null) {
				if (!cursor.enabled() || !visited.add(cursor.id()) || visited.size() > 8) {
					valid = false;
					break;
				}
				ancestors.add(cursor.id());
				if (cursor.parentId() == null) {
					// 仅有有效应用祖先的页面进入导航，不为存储中的游离页面生成应用。
					if (!"DIRECTORY".equals(cursor.kind())) {
						valid = false;
					}
					break;
				}
				cursor = byId.get(cursor.parentId());
				if (cursor == null || !"DIRECTORY".equals(cursor.kind())) {
					valid = false;
					break;
				}
			}
			if (valid) {
				visible.addAll(ancestors);
			}
		}
		return menus.stream().filter(menu -> visible.contains(menu.id())).toList();
	}

	/**
	 * 新增菜单并审计。
	 * @param command 菜单配置
	 * @return 新菜单
	 */
	@Transactional
	@RequiresPermission(value = MANAGE_PERMISSION, write = true)
	public Menu create(MenuCommand command) {
		lockForWrite();
		Menu menu = candidate(UUID.randomUUID().toString(), command, 0);
		List<Menu> menus = new ArrayList<>(this.menuRepository.findAll());
		menus.add(menu);
		validateTree(menus);
		this.menuRepository.insert(menu);
		recordMenuAudit("CREATE", null, menu);
		logger.info("菜单已创建 menuId={} version={}", menu.id(), menu.version());
		return menu;
	}

	/**
	 * 替换菜单并校验预期版本。
	 * @param id 菜单标识
	 * @param command 完整配置和预期版本
	 * @return 新版本菜单
	 */
	@Transactional
	@RequiresPermission(value = MANAGE_PERMISSION, write = true)
	public Menu update(String id, MenuCommand command) {
		lockForWrite();
		List<Menu> menus = new ArrayList<>(this.menuRepository.findAll());
		Menu before = findMenu(menus, id);
		checkVersion(command.version(), before);
		Menu after = candidate(id, command, Math.addExact(before.version(), 1));
		menus.remove(before);
		menus.add(after);
		validateTree(menus);
		if (!this.menuRepository.update(after, command.version())) {
			throw conflict("菜单已被其他操作修改");
		}
		recordMenuAudit("UPDATE", before, after);
		logger.info("菜单已更新 menuId={} version={}", after.id(), after.version());
		return after;
	}

	/**
	 * 删除无子项菜单。
	 * @param id 菜单标识
	 */
	@Transactional
	@RequiresPermission(value = MANAGE_PERMISSION, write = true)
	public void delete(String id) {
		lockForWrite();
		List<Menu> menus = this.menuRepository.findAll();
		Menu before = findMenu(menus, id);
		if (menus.stream().anyMatch(menu -> id.equals(menu.parentId()))) {
			throw conflict("请先移除子菜单");
		}
		if (!this.menuRepository.delete(id)) {
			throw conflict("菜单已被其他操作修改");
		}
		recordMenuAudit("DELETE", before, null);
		logger.info("菜单已删除 menuId={} version={}", before.id(), before.version());
	}

	/**
	 * 在权限拦截器已取得授权锁后锁定菜单树。
	 */
	private void lockForWrite() {
		this.menuRepository.lockTree();
	}

	/**
	 * 记录菜单白名单字段，稳定主体来自服务端验证后的OIDC用户。
	 * @param operation 操作编码
	 * @param before 变更前菜单，新增时为空
	 * @param after 变更后菜单，删除时为空
	 */
	private void recordMenuAudit(String operation, Menu before, Menu after) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof OidcUser user) || user.getIssuer() == null) {
			throw new BusinessException(401, "UNAUTHENTICATED", "请先登录");
		}
		Menu resource = after == null ? before : after;
		AuthenticatedIdentity actor = new AuthenticatedIdentity(user.getIssuer().toString(), user.getSubject(),
				user.getPreferredUsername());
		this.operationAuditService.recordOperation(new OperationAuditEvent("MENU", resource.id(), operation, actor,
				"菜单" + operation + "：" + resource.name(), snapshot(before), snapshot(after), null,
				(long) resource.version()));
	}

	/**
	 * 提取九个菜单业务字段，使用可含null值的Map保留根目录及目录入口的空值语义。
	 * @param menu 菜单配置，缺少时为空
	 * @return 白名单快照
	 */
	private Map<String, Object> snapshot(Menu menu) {
		if (menu == null) {
			return null;
		}
		Map<String, Object> state = new HashMap<>();
		state.put("id", menu.id());
		state.put("parentId", menu.parentId());
		state.put("kind", menu.kind());
		state.put("name", menu.name());
		state.put("icon", menu.icon());
		state.put("sortOrder", menu.sortOrder());
		state.put("enabled", menu.enabled());
		state.put("entryCode", menu.entryCode());
		state.put("version", menu.version());
		return state;
	}

	/**
	 * 校验完整输入。
	 * @param id 标识
	 * @param command 输入
	 * @param version 新版本
	 * @return 不可变配置
	 */
	private Menu candidate(String id, MenuCommand command, int version) {
		if (command == null || command.name() == null || command.name().isBlank() || command.name().length() > 80
				|| command.sortOrder() == null || command.enabled() == null || !MenuIconCatalog.supports(command.icon())
				|| !("DIRECTORY".equals(command.kind()) || "ENTRY".equals(command.kind()))) {
			throw invalid("菜单名称、类型、图标及状态必须有效");
		}
		if (command.parentId() != null && (command.parentId().isBlank() || command.parentId().length() > 36)) {
			throw invalid("父目录标识无效");
		}
		if ("DIRECTORY".equals(command.kind()) && command.entryCode() != null) {
			throw invalid("目录不能绑定入口");
		}
		if ("ENTRY".equals(command.kind()) && this.capabilityRegistry.entries()
			.stream()
			.noneMatch(entry -> entry.entryCode().equals(command.entryCode()))) {
			throw invalid("请选择已注册入口");
		}
		// 约束当前命令，允许旧版本的多个根页面逐个归入应用，不因其他旧记录阻塞整理。
		if ("ENTRY".equals(command.kind()) && command.parentId() == null) {
			throw invalid("页面必须放在应用或分组内");
		}
		return new Menu(id, command.parentId(), command.kind(), command.name().strip(), command.icon(),
				command.sortOrder(), command.enabled(), command.entryCode(), version);
	}

	/**
	 * 校验整棵树，移动子树时也检查后代深度。
	 * @param menus 候选树
	 */
	private void validateTree(List<Menu> menus) {
		if (menus.size() > 500) {
			throw invalid("菜单最多允许500项");
		}
		Map<String, Menu> byId = new HashMap<>();
		for (Menu menu : menus) {
			byId.put(menu.id(), menu);
		}
		for (Menu menu : menus) {
			Set<String> visited = new HashSet<>();
			Menu cursor = menu;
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
				if (cursor == null || !"DIRECTORY".equals(cursor.kind())) {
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
	private Menu findMenu(List<Menu> menus, String id) {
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
	private void checkVersion(Integer version, Menu menu) {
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
