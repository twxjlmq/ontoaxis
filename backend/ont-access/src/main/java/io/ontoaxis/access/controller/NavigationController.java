package io.ontoaxis.access.controller;

import io.ontoaxis.access.service.NavigationService;
import io.ontoaxis.platform.dto.NavigationItemDTO;
import io.ontoaxis.platform.web.ListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 查询当前会话可见导航，仅承担协议适配。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "navigation", description = "查询当前会话可见导航，仅承担协议适配。")
@RestController
@RequestMapping("/api/system/navigation")
public class NavigationController {

	private final NavigationService navigationService;

	/**
	 * 装配查询服务。
	 * @param navigationService 菜单与入口查询用例
	 */
	public NavigationController(NavigationService navigationService) {
		this.navigationService = navigationService;
	}

	/**
	 * 读取当前会话可见导航。
	 * @return 不可缓存的集合响应
	 */
	@Operation(operationId = "navigationList", summary = "读取当前会话可见导航。")
	@GetMapping("/list")
	public ListResponse<NavigationItemDTO> list() {
		return ListResponse.success(this.navigationService.navigation());
	}

}
