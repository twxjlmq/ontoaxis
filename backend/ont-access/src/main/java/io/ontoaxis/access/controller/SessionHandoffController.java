package io.ontoaxis.access.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import io.ontoaxis.access.CurrentUserView;
import io.ontoaxis.access.vo.ExchangeSessionHandoffVO;
import io.ontoaxis.access.vo.SessionHandoffVO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AdministratorIdentityLookup;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.web.dto.SessionHandoffDTO;
import io.ontoaxis.web.security.session.SessionHandoffService;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 为新标签页签发并核验一次性会话交接令牌。
 *
 * <p>
 * 签发要求当前浏览器会话已认证并准入；核验允许匿名请求携带令牌，成功后必要时为当前标签页建立同一可信会话，
 * 使新标签页不依赖复制或重复登录即可访问目标页面。令牌不进入日志或响应之外的持久存储。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "session-handoff", description = "签发与核验新标签页的一次性会话交接令牌。")
@RestController
@RequestMapping("/api/session/handoff")
public class SessionHandoffController {

	private final SessionHandoffService sessionHandoffService;

	private final AdministratorIdentityLookup administratorService;

	private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

	/**
	 * 创建新标签页会话交接控制器。
	 * @param sessionHandoffService 一次性交接令牌签发与核验
	 * @param administratorService 本枢管理员授权查询
	 */
	public SessionHandoffController(SessionHandoffService sessionHandoffService,
			AdministratorIdentityLookup administratorService) {
		this.sessionHandoffService = sessionHandoffService;
		this.administratorService = administratorService;
	}

	/**
	 * 为当前已登录会话签发新标签页交接令牌。
	 * @param authentication 当前可信认证
	 * @return 一次性令牌及有效期
	 */
	@Operation(operationId = "sessionHandoffIssue", summary = "为当前会话签发新标签页一次性交接令牌。")
	@PostMapping
	public DataResponse<SessionHandoffVO> issue(@Parameter(hidden = true) Authentication authentication) {
		SessionHandoffDTO handoff = this.sessionHandoffService.issue(authentication);
		return DataResponse.success(new SessionHandoffVO(handoff.token(), handoff.expiresInSeconds()));
	}

	/**
	 * 核验交接令牌，必要时在当前浏览器建立同一用户的会话。
	 * @param request 页面携带的一次性令牌
	 * @param httpRequest 当前HTTP请求
	 * @param httpResponse 当前HTTP响应
	 * @return 最小当前用户信息
	 */
	@Operation(operationId = "sessionHandoffExchange", summary = "核验新标签页交接令牌并确认或建立会话。")
	@PostMapping("/exchange")
	public DataResponse<CurrentUserView> exchange(@Valid @RequestBody ExchangeSessionHandoffVO request,
			@Parameter(hidden = true) HttpServletRequest httpRequest,
			@Parameter(hidden = true) HttpServletResponse httpResponse) {
		Authentication authentication = this.sessionHandoffService.consume(request.token())
			.orElseThrow(() -> new BusinessException(401, "SESSION_HANDOFF_INVALID", "页面会话令牌无效或已过期，请重新登录。"));
		OidcUser oidcUser = (OidcUser) authentication.getPrincipal();
		this.saveSession(authentication, httpRequest, httpResponse);
		String username = oidcUser.getPreferredUsername() == null ? "" : oidcUser.getPreferredUsername();
		String name = AuthenticatedIdentity.fromOidcUser(oidcUser).displayName();
		String displayName = name.isBlank() ? username : name;
		return DataResponse.success(new CurrentUserView(oidcUser.getSubject(), username, displayName,
				this.administratorService.isAdministrator(oidcUser.getIssuer().toString(), oidcUser.getSubject())));
	}

	/**
	 * 将原会话认证写入当前请求对应的安全上下文与会话。
	 * @param authentication 已核验的原会话认证
	 * @param request 当前HTTP请求
	 * @param response 当前HTTP响应
	 */
	private void saveSession(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
		if (request.getSession(false) != null) {
			request.changeSessionId();
		}
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		this.securityContextRepository.saveContext(context, request, response);
	}

}
