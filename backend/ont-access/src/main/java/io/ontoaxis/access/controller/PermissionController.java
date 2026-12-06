package io.ontoaxis.access.controller;

import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.web.ListResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配代码注册权限目录的查询的HTTP请求，响应禁止缓存。
 * <p>
 * 业务鉴权与事务由{@link RolePermissionService}负责，本控制器仅处理该资源的协议适配。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/access/permission")
public class PermissionController {

	private final RolePermissionService rolePermissionService;

	/**
	 * 创建代码注册权限目录的查询控制器。
	 * @param rolePermissionService 对应的业务服务
	 */
	public PermissionController(RolePermissionService rolePermissionService) {
		this.rolePermissionService = rolePermissionService;
	}

	/**
	 * 执行权限目录查询用例。
	 * @return 用例执行结果
	 */
	@GetMapping("/list")
	public ResponseEntity<ListResponse<PermissionDefinition>> list() {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(ListResponse.success(this.rolePermissionService.findPermissions()));
	}

}
