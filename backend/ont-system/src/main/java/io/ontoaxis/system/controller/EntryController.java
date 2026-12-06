package io.ontoaxis.system.controller;

import io.ontoaxis.platform.capability.NavigationEntry;
import io.ontoaxis.platform.web.ListResponse;
import io.ontoaxis.system.service.MenuService;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 查询可信入口目录，仅承担协议适配。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/system/entry")
public class EntryController {

	private final MenuService menuService;

	/**
	 * 装配查询服务。
	 * @param menuService 菜单与入口查询用例
	 */
	public EntryController(MenuService menuService) {
		this.menuService = menuService;
	}

	/**
	 * 读取可信入口目录。
	 * @return 不可缓存的集合响应
	 */
	@GetMapping("/list")
	public ResponseEntity<ListResponse<NavigationEntry>> list() {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(ListResponse.success(this.menuService.listEntries()));
	}

}
