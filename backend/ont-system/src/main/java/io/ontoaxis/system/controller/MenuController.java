package io.ontoaxis.system.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.ontoaxis.platform.capability.NavigationEntry;
import io.ontoaxis.system.service.Menu;
import io.ontoaxis.system.service.MenuCommand;
import io.ontoaxis.system.service.MenuService;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 提供全局菜单维护和当前身份导航接口。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@RestController
@RequestMapping("/api/system")
public class MenuController {

	private final MenuService menuService;

	/**
	 * 创建接口。
	 * @param menuService 菜单服务
	 */
	public MenuController(MenuService menuService) {
		this.menuService = menuService;
	}

	/**
	 * 读取菜单。
	 * @return 全量配置
	 */
	@GetMapping("/menus")
	public ResponseEntity<List<Menu>> menus() {
		return response(this.menuService.listMenus());
	}

	/**
	 * 读取入口。
	 * @return 可信目录
	 */
	@GetMapping("/entries")
	public ResponseEntity<List<NavigationEntry>> entries() {
		return response(this.menuService.listEntries());
	}

	/**
	 * 读取导航。
	 * @return 本人可见菜单
	 */
	@GetMapping("/navigation")
	public ResponseEntity<List<Menu>> navigation() {
		return response(this.menuService.navigation());
	}

	/**
	 * 新增菜单。
	 * @param command 配置
	 * @return 菜单
	 */
	@PostMapping("/menus/create")
	public ResponseEntity<Menu> create(@Valid @RequestBody MenuCommand command) {
		return response(this.menuService.create(command));
	}

	/**
	 * 修改菜单。
	 * @param id 标识
	 * @param command 配置
	 * @return 新版本
	 */
	@PostMapping("/menus/{id}/update")
	public ResponseEntity<Menu> update(@PathVariable String id, @Valid @RequestBody MenuCommand command) {
		return response(this.menuService.update(id, command));
	}

	/**
	 * 删除菜单。
	 * @param id 标识
	 * @param request 版本
	 * @return 删除结果
	 */
	@PostMapping("/menus/{id}/delete")
	public ResponseEntity<DeletionResult> delete(@PathVariable String id, @Valid @RequestBody VersionRequest request) {
		this.menuService.delete(id, request.version());
		return response(new DeletionResult(true));
	}

	/**
	 * 统一禁止缓存。
	 * @param body 返回体
	 * @param <T> 返回类型
	 * @return 无缓存响应
	 */
	private <T> ResponseEntity<T> response(T body) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
	}

	/**
	 * 删除请求的乐观版本。
	 *
	 * @param version 客户端读取的菜单版本
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	public record VersionRequest(@NotNull @PositiveOrZero Integer version) {
	}

	/**
	 * 删除操作成功标记。
	 *
	 * @param success 菜单已删除时为true
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	public record DeletionResult(boolean success) {
	}

}
