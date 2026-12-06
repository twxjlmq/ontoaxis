package io.ontoaxis.access.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.platform.web.BaseResponse;
import io.ontoaxis.platform.web.DataResponse;
import io.ontoaxis.platform.web.PageRequest;
import io.ontoaxis.platform.web.PageResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配角色定义的查询、创建、修改和删除的HTTP请求，响应禁止缓存。
 * <p>
 * 业务鉴权与事务由{@link RoleManagementService}负责，本控制器仅处理该资源的协议适配。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/access/role")
public class RoleController {

	private final RoleManagementService roleManagementService;

	/**
	 * 创建角色定义的查询、创建、修改和删除控制器。
	 * @param roleManagementService 对应的业务服务
	 */
	public RoleController(RoleManagementService roleManagementService) {
		this.roleManagementService = roleManagementService;
	}

	/**
	 * 执行角色分页查询用例。
	 * @param q 角色编码或名称搜索词
	 * @param pageRequest 统一分页参数及默认值
	 * @return 用例执行结果
	 */
	@GetMapping("/list")
	public ResponseEntity<PageResponse<RoleView>> list(@RequestParam(defaultValue = "") String q,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<RoleView> result = this.roleManagementService.findRoles(q, pageRequest.getPage(),
				pageRequest.getPageSize());
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(PageResponse.success(result.items(), result.total(), pageRequest));
	}

	/**
	 * 执行角色创建用例。
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/create")
	public ResponseEntity<DataResponse<RoleView>> create(@Valid @RequestBody CreateRole request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse
				.success(this.roleManagementService.createRole(request.code(), request.name(), request.enabled())));
	}

	/**
	 * 执行角色更新用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/{roleId}/update")
	public ResponseEntity<DataResponse<RoleView>> update(@PathVariable String roleId,
			@Valid @RequestBody UpdateRole request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse.success(this.roleManagementService.updateRole(roleId, request.name(), request.enabled(),
					request.version())));
	}

	/**
	 * 执行角色删除用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 删除成功结果
	 */
	@PostMapping("/{roleId}/delete")
	public ResponseEntity<BaseResponse> delete(@PathVariable String roleId) {
		this.roleManagementService.deleteRole(roleId);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(BaseResponse.success());
	}

	/**
	 * 创建角色请求。
	 *
	 * @param code 新角色的稳定编码
	 * @param name 角色显示名称
	 * @param enabled 初始启用状态
	 * @author 乌草坡
	 * @since 0.1.0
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
	 * @since 0.1.0
	 */
	public record UpdateRole(String name, @NotNull Boolean enabled, @NotNull @PositiveOrZero Long version) {
	}

}
