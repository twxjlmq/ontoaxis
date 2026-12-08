package io.ontoaxis.access.controller;

import io.ontoaxis.access.CurrentUserView;
import io.ontoaxis.platform.security.identity.AdministratorIdentityLookup;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 通过受保护端点返回已准入用户的最小展示信息。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "session", description = "通过受保护端点返回已准入用户的最小展示信息。")
@RestController
@RequestMapping("/api/session")
public class SessionController {

	private final AdministratorIdentityLookup administratorService;

	/**
	 * 创建当前会话查询入口。
	 * @param administratorService 本枢授权查询，不使用上游角色推断管理员
	 */
	public SessionController(AdministratorIdentityLookup administratorService) {
		this.administratorService = administratorService;
	}

	/**
	 * 获取已通过请求准入检查的当前用户。
	 * @param oidcUser 安全上下文内的可信 OIDC 用户
	 * @return 不可缓存的用户信息
	 */
	@Operation(operationId = "sessionCurrentUser", summary = "获取已通过请求准入检查的当前用户。")
	@GetMapping("/current")
	public DataResponse<CurrentUserView> currentUser(@AuthenticationPrincipal OidcUser oidcUser) {
		String username = oidcUser.getPreferredUsername() == null ? "" : oidcUser.getPreferredUsername();
		String name = AuthenticatedIdentity.fromOidcUser(oidcUser).displayName();
		String displayName = name.isBlank() ? username : name;
		return DataResponse.success(new CurrentUserView(oidcUser.getSubject(), username, displayName,
				this.administratorService.isAdministrator(oidcUser.getIssuer().toString(), oidcUser.getSubject())));
	}

}
