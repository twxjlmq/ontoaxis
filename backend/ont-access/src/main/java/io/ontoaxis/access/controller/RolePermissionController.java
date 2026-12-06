package io.ontoaxis.access.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.platform.web.DataResponse;
import io.ontoaxis.platform.web.ListResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配角色权限关联的查询、增量授权和整批替换的HTTP请求，响应禁止缓存。
 * <p>
 * 业务鉴权与事务由{@link RolePermissionService}负责，本控制器仅处理该资源的协议适配。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/access/role/{roleId}/permission")
public class RolePermissionController {

	private final RolePermissionService rolePermissionService;

	/**
	 * 创建角色权限关联的查询、增量授权和整批替换控制器。
	 * @param rolePermissionService 对应的业务服务
	 */
	public RolePermissionController(RolePermissionService rolePermissionService) {
		this.rolePermissionService = rolePermissionService;
	}

	/**
	 * 查询目标角色已配置的权限。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 用例执行结果
	 */
	@GetMapping("/list")
	public ResponseEntity<ListResponse<String>> list(@PathVariable String roleId) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(ListResponse.success(this.rolePermissionService.findRolePermissions(roleId)));
	}

	/**
	 * 执行角色权限替换用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/replace")
	public ResponseEntity<DataResponse<RoleView>> replace(@PathVariable String roleId,
			@Valid @RequestBody Permissions request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse.success(this.rolePermissionService.replaceRolePermissions(roleId,
					request.permissionCodes(), request.version())));
	}

	/**
	 * 增量新增角色权限。
	 * @param roleId 角色标识
	 * @param request 新增权限
	 * @return 更新角色
	 */
	@PostMapping("/grant")
	public ResponseEntity<DataResponse<RoleView>> grant(@PathVariable String roleId,
			@Valid @RequestBody PermissionDelta request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse
				.success(this.rolePermissionService.grantRolePermissions(roleId, request.permissionCodes())));
	}

	/**
	 * 增量撤销角色权限。
	 * @param roleId 角色标识
	 * @param request 撤销权限
	 * @return 更新角色
	 */
	@PostMapping("/revoke")
	public ResponseEntity<DataResponse<RoleView>> revoke(@PathVariable String roleId,
			@Valid @RequestBody PermissionDelta request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse
				.success(this.rolePermissionService.revokeRolePermissions(roleId, request.permissionCodes())));
	}

	/**
	 * 原子提交授权差量。
	 * @param roleId 角色标识
	 * @param request 差量集合
	 * @return 更新角色
	 */
	@PostMapping("/change")
	public ResponseEntity<DataResponse<RoleView>> change(@PathVariable String roleId,
			@Valid @RequestBody PermissionChange request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse.success(this.rolePermissionService.changeRolePermissions(roleId,
					request.grantedPermissionCodes(), request.revokedPermissionCodes())));
	}

	/**
	 * 角色权限修改请求。
	 *
	 * @param permissionCodes 完整替换的已注册权限集合
	 * @param version 客户端读取的角色版本
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Permissions(List<String> permissionCodes, @NotNull @PositiveOrZero Long version) {
	}

	/**
	 * 权限增量请求。
	 *
	 * @param permissionCodes 待新增或撤销的权限编码
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record PermissionDelta(@NotNull List<String> permissionCodes) {
	}

	/**
	 * 页面授权差量请求。
	 *
	 * @param grantedPermissionCodes 本次新增的权限编码
	 * @param revokedPermissionCodes 本次撤销的权限编码
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record PermissionChange(@NotNull List<String> grantedPermissionCodes,
			@NotNull List<String> revokedPermissionCodes) {
	}

}
