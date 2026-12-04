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
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.NavigationEntry;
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
 * @since 0.1.0-SNAPSHOT
 */
public class DefaultMenuService implements MenuService {

	private static final Logger logger = LoggerFactory.getLogger(DefaultMenuService.class);

	private static final Set<String> ICONS = Set.of("Setting", "User", "Menu", "Folder", "Document", "HomeFilled",
			"Grid", "Tools", "DataAnalysis");

	private final MenuRepository menuRepository;

	private final AuthorizationService authorizationService;

	private final CapabilityRegistry capabilityRegistry;

	/**
	 * 创建菜单用例。
	 * @param menuRepository 菜单仓储
	 * @param authorizationService 权限能力
	 * @param capabilityRegistry 可信入口目录
	 */
	public DefaultMenuService(MenuRepository menuRepository, AuthorizationService authorizationService,
			CapabilityRegistry capabilityRegistry) {
		this.menuRepository = menuRepository;
		this.authorizationService = authorizationService;
		this.capabilityRegistry = capabilityRegistry;
	}

	/**
	 * 查询全量管理配置。
	 * @return 全部菜单
	 */
	public List<Menu> listMenus() {
		this.authorizationService.requirePermission(MANAGE_PERMISSION);
		return this.menuRepository.findAll();
	}

	/**
	 * 查询可绑定的受控入口。
	 * @return 可信入口
	 */
	public List<NavigationEntry> listEntries() {
		this.authorizationService.requirePermission(MANAGE_PERMISSION);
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
	public Menu create(MenuCommand command) {
		lockForWrite();
		Menu menu = candidate(UUID.randomUUID().toString(), command, 0);
		List<Menu> menus = new ArrayList<>(this.menuRepository.findAll());
		menus.add(menu);
		validateTree(menus);
		this.menuRepository.insert(menu);
		this.menuRepository.audit(null, menu, actor());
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
		this.menuRepository.audit(before, after, actor());
		logger.info("菜单已更新 menuId={} version={}", after.id(), after.version());
		return after;
	}

	/**
	 * 删除无子项菜单。
	 * @param id 菜单标识
	 * @param version 预期版本
	 */
	@Transactional
	public void delete(String id, Integer version) {
		lockForWrite();
		List<Menu> menus = this.menuRepository.findAll();
		Menu before = findMenu(menus, id);
		checkVersion(version, before);
		if (menus.stream().anyMatch(menu -> id.equals(menu.parentId()))) {
			throw conflict("请先移除子菜单");
		}
		if (!this.menuRepository.delete(id, version)) {
			throw conflict("菜单已被其他操作修改");
		}
		this.menuRepository.audit(before, null, actor());
		logger.info("菜单已删除 menuId={} version={}", before.id(), before.version());
	}

	/**
	 * 按固定顺序锁定权限变更与菜单树。
	 */
	private void lockForWrite() {
		this.authorizationService.requirePermissionForWrite(MANAGE_PERMISSION);
		this.menuRepository.lockTree();
	}

	/**
	 * 读取服务端审计主体。
	 * @return 认证名称
	 */
	private String actor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()) {
			throw new BusinessException(401, "UNAUTHENTICATED", "请先登录");
		}
		if (authentication.getPrincipal() instanceof OidcUser user) {
			return user.getIssuer() + "\n" + user.getSubject();
		}
		return authentication.getName();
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
				|| command.sortOrder() == null || command.enabled() == null
				|| !ICONS.contains(command.icon() == null ? "" : command.icon())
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
