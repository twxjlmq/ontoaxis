package io.ontoaxis.access.controller;

import jakarta.validation.Valid;

import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.access.service.RoleMemberService;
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
 * 适配角色成员的查询、分配和撤销的HTTP请求，响应禁止缓存。
 * <p>
 * 业务鉴权与事务由{@link RoleMemberService}负责，本控制器仅处理该资源的协议适配。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/access/role/{roleId}/member")
public class RoleMemberController {

	private final RoleMemberService roleMemberService;

	/**
	 * 创建角色成员的查询、分配和撤销控制器。
	 * @param roleMemberService 对应的业务服务
	 */
	public RoleMemberController(RoleMemberService roleMemberService) {
		this.roleMemberService = roleMemberService;
	}

	/**
	 * 执行成员清单查询用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 用例执行结果
	 */
	@GetMapping("/list")
	public ResponseEntity<ListResponse<IdentityView>> list(@PathVariable String roleId) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(ListResponse.success(this.roleMemberService.findRoleMembers(roleId)));
	}

	/**
	 * 将已登记的可信身份分配给角色。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/assign")
	public ResponseEntity<DataResponse<RoleView>> assign(@PathVariable String roleId,
			@Valid @RequestBody Member request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse
				.success(this.roleMemberService.assignRoleMember(roleId, request.issuer(), request.subject())));
	}

	/**
	 * 撤销指定角色成员，保护最后一名管理员。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param request 经过边界校验的命令
	 * @return 用例执行结果
	 */
	@PostMapping("/revoke")
	public ResponseEntity<DataResponse<RoleView>> revoke(@PathVariable String roleId,
			@Valid @RequestBody Member request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse
				.success(this.roleMemberService.revokeRoleMember(roleId, request.issuer(), request.subject())));
	}

	/**
	 * 成员角色修改请求。
	 *
	 * @param issuer 已登记身份的可信签发者
	 * @param subject 所选身份的稳定主体标识
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Member(String issuer, String subject) {
	}

}
