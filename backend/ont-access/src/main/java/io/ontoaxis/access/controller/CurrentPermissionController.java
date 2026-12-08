package io.ontoaxis.access.controller;

import io.ontoaxis.platform.security.authorization.AuthorizationService;
import io.ontoaxis.platform.web.ListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配当前会话有效权限的查询的HTTP请求，响应禁止缓存。
 * <p>
 * 业务鉴权与事务由{@link AuthorizationService}负责，本控制器仅处理该资源的协议适配。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "currentPermission", description = "适配当前会话有效权限的查询的HTTP请求，响应禁止缓存。")
@RestController
@RequestMapping("/api/access/current-permission")
public class CurrentPermissionController {

	private final AuthorizationService authorizationService;

	/**
	 * 创建当前会话有效权限的查询控制器。
	 * @param authorizationService 对应的业务服务
	 */
	public CurrentPermissionController(AuthorizationService authorizationService) {
		this.authorizationService = authorizationService;
	}

	/**
	 * 查询当前会话实时有效的权限编码。
	 * @return 用例执行结果
	 */
	@Operation(operationId = "currentPermissionList", summary = "查询当前会话实时有效的权限编码。")
	@GetMapping("/list")
	public ListResponse<String> list() {
		return ListResponse.success(this.authorizationService.currentPermissions().stream().sorted().toList());
	}

}
