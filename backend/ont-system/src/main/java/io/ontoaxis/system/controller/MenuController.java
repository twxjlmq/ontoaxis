package io.ontoaxis.system.controller;

import jakarta.validation.Valid;

import io.ontoaxis.platform.web.BaseResponse;
import io.ontoaxis.platform.web.DataResponse;
import io.ontoaxis.platform.web.ListResponse;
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
 * 只适配菜单定义管理，业务鉴权和事务由{@link MenuService}负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/system/menu")
public class MenuController {

	private final MenuService menuService;

	/**
	 * 创建菜单管理接口。
	 * @param menuService 菜单用例
	 */
	public MenuController(MenuService menuService) {
		this.menuService = menuService;
	}

	/**
	 * 查询菜单列表。
	 * @return 不可缓存的菜单集合响应
	 */
	@GetMapping("/list")
	public ResponseEntity<ListResponse<Menu>> list() {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(ListResponse.success(this.menuService.listMenus()));
	}

	/**
	 * 创建菜单。
	 * @param command 菜单命令
	 * @return 新建菜单响应
	 */
	@PostMapping("/create")
	public ResponseEntity<DataResponse<Menu>> create(@Valid @RequestBody MenuCommand command) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse.success(this.menuService.create(command)));
	}

	/**
	 * 修改菜单。
	 * @param id 菜单标识
	 * @param command 更新命令
	 * @return 更新后的菜单响应
	 */
	@PostMapping("/{id}/update")
	public ResponseEntity<DataResponse<Menu>> update(@PathVariable String id, @Valid @RequestBody MenuCommand command) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse.success(this.menuService.update(id, command)));
	}

	/**
	 * 删除菜单。
	 * @param id 菜单标识
	 * @return 仅含code/msg的成功响应
	 */
	@PostMapping("/{id}/delete")
	public ResponseEntity<BaseResponse> delete(@PathVariable String id) {
		this.menuService.delete(id);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(BaseResponse.success());
	}

}
