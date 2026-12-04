package io.ontoaxis.access.controller;

import java.util.List;
import java.util.Set;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import io.ontoaxis.access.service.AccessManagementService;
import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.platform.capability.PermissionDefinition;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 将角色管理 HTTP 请求适配到显式授权用例，所有结果禁止缓存。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@RestController
public class AccessManagementController {

	private final AccessManagementService accessManagementService;

	/**
	 * 创建访问管理 HTTP 适配器。
	 * @param accessManagementService 显式校验当前身份的管理用例
	 */
	public AccessManagementController(AccessManagementService accessManagementService) {
		this.accessManagementService = accessManagementService;
	}

	/**
	 * 为成功结果设置禁止缓存的响应头。
	 * @param body 成功响应内容
	 * @return 用例执行结果
	 */
	private <T> ResponseEntity<T> response(T body) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
	}

	/**
	 * 执行角色分页查询用例。
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/roles")
	public ResponseEntity<AccessPage<RoleView>> roles(@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize) {
		return response(this.accessManagementService.roles(q, page, pageSize));
	}

	/**
	 * 执行权限目录查询用例。
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/permissions")
	public ResponseEntity<List<PermissionDefinition>> permissions() {
		return response(this.accessManagementService.permissions());
	}

	/**
	 * 执行capabilities用例。
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/capabilities")
	public ResponseEntity<Set<String>> capabilities() {
		return response(this.accessManagementService.currentPermissions());
	}

	/**
	 * 执行角色创建用例。
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/create")
	public ResponseEntity<RoleView> create(@Valid @RequestBody CreateRole request) {
		return response(this.accessManagementService.create(request.code(), request.name(), request.enabled()));
	}

	/**
	 * 执行角色更新用例。
	 * @param code 稳定角色或权限编码
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{code}/update")
	public ResponseEntity<RoleView> update(@PathVariable String code, @Valid @RequestBody UpdateRole request) {
		return response(
				this.accessManagementService.update(code, request.name(), request.enabled(), request.version()));
	}

	/**
	 * 执行角色删除用例。
	 * @param code 稳定角色或权限编码
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{code}/delete")
	public ResponseEntity<Success> delete(@PathVariable String code, @Valid @RequestBody Version request) {
		this.accessManagementService.delete(code, request.version());
		return response(new Success(true));
	}

	/**
	 * 查询目标角色已配置的权限。
	 * @param code 稳定角色或权限编码
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/roles/{code}/permissions")
	public ResponseEntity<List<String>> rolePermissions(@PathVariable String code) {
		return response(this.accessManagementService.rolePermissions(code));
	}

	/**
	 * 执行角色权限替换用例。
	 * @param code 稳定角色或权限编码
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{code}/permissions")
	public ResponseEntity<RoleView> savePermissions(@PathVariable String code,
			@Valid @RequestBody Permissions request) {
		return response(
				this.accessManagementService.savePermissions(code, request.permissionCodes(), request.version()));
	}

	/**
	 * 执行身份目录查询用例。
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/identities")
	public ResponseEntity<AccessPage<IdentityView>> identities(@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize) {
		return response(this.accessManagementService.identities(q, page, pageSize));
	}

	/**
	 * 执行成员清单查询用例。
	 * @param code 稳定角色或权限编码
	 * @return 用例执行结果
	 */
	@GetMapping("/api/access/roles/{code}/members")
	public ResponseEntity<List<IdentityView>> members(@PathVariable String code) {
		return response(this.accessManagementService.members(code));
	}

	/**
	 * 将已登记的可信身份分配给角色。
	 * @param code 稳定角色或权限编码
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{code}/members/assign")
	public ResponseEntity<RoleView> assign(@PathVariable String code, @Valid @RequestBody Member request) {
		return response(this.accessManagementService.member(code, request.issuer(), request.subject(),
				request.version(), true));
	}

	/**
	 * 撤销指定角色成员，保护最后一名管理员。
	 * @param code 稳定角色或权限编码
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/api/access/roles/{code}/members/revoke")
	public ResponseEntity<RoleView> revoke(@PathVariable String code, @Valid @RequestBody Member request) {
		return response(this.accessManagementService.member(code, request.issuer(), request.subject(),
				request.version(), false));
	}

	/**
	 * 创建角色请求。
	 *
	 * @param code 新角色的稳定编码
	 * @param name 角色显示名称
	 * @param enabled 初始启用状态
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	public record CreateRole(String code, String name, @NotNull Boolean enabled) {
	}

	/**
	 * 修改角色请求。
	 *
	 * @param name 修改后的角色显示名称
	 * @param enabled 目标启用状态
	 * @param version 客户端读取的角色版本
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	public record UpdateRole(String name, @NotNull Boolean enabled, @NotNull @PositiveOrZero Long version) {
	}

	/**
	 * 并发版本请求。
	 *
	 * @param version 客户端读取的角色版本
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	public record Version(@NotNull @PositiveOrZero Long version) {
	}

	/**
	 * 角色权限修改请求。
	 *
	 * @param permissionCodes 完整替换的已注册权限集合
	 * @param version 客户端读取的角色版本
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	public record Permissions(List<String> permissionCodes, @NotNull @PositiveOrZero Long version) {
	}

	/**
	 * 成员角色修改请求。
	 *
	 * @param issuer 已登记身份的可信签发者
	 * @param subject 所选身份的稳定主体标识
	 * @param version 客户端读取的角色版本
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	public record Member(String issuer, String subject, @NotNull @PositiveOrZero Long version) {
	}

	/**
	 * 操作成功结果。
	 *
	 * @param success 命令已成功提交时为true
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	public record Success(boolean success) {
	}

}
