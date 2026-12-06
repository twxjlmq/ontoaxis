package io.ontoaxis.platform.security.login;

import java.io.Serializable;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Set;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * 为标准 OIDC 授权请求仓库及登录结果增加安全的关联诊断日志。
 * <p>
 * 所有授权请求保存、读取、消费仍委托 Spring 标准仓库；诊断快照不参与授权决策。 每个会话仅保留一个有界快照，匹配消费时移除；请求属性保留本次快照供结果日志使用。
 * 日志只使用随机诊断编号、主机/端口、存在性和分类，不记录会话ID、state、摘要、 授权码、PKCE、nonce、令牌、用户信息或异常原文。实例编号变化可辅助判断服务重启。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class OidcLoginDiagnostics implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

	private static final Logger logger = LoggerFactory.getLogger(OidcLoginDiagnostics.class);

	private static final String SESSION_ATTRIBUTE = OidcLoginDiagnostics.class.getName() + ".attempt";

	private static final String REQUEST_ATTRIBUTE = OidcLoginDiagnostics.class.getName() + ".lookup";

	private static final Set<String> ERROR_CODES = Set.of("authorization_request_not_found", "invalid_request",
			"invalid_token_response", "invalid_id_token", "invalid_user_info_response", "invalid_nonce",
			"invalid_state_parameter", "invalid_scope", "access_denied", "server_error", "temporarily_unavailable",
			"invalid_client", "invalid_grant", "unauthorized_client", "unsupported_response_type",
			"authentication_failed", "identity_observation_unavailable", "initialization_unavailable",
			"identity_not_admitted");

	private final AuthorizationRequestRepository<OAuth2AuthorizationRequest> authorizationRequestRepository;

	private final String instanceId = UUID.randomUUID().toString();

	/**
	 * 创建单实例诊断能力，复用框架标准授权请求仓库。
	 */
	public OidcLoginDiagnostics() {
		this.authorizationRequestRepository = new HttpSessionOAuth2AuthorizationRequestRepository();
	}

	@Override
	public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
		return this.authorizationRequestRepository.loadAuthorizationRequest(request);
	}

	@Override
	public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request,
			HttpServletResponse response) {
		if (authorizationRequest == null) {
			removeAuthorizationRequest(request, response);
			return;
		}
		HttpSession existingSession = request.getSession(false);
		LoginAttempt previous = findAttempt(existingSession);
		this.authorizationRequestRepository.saveAuthorizationRequest(authorizationRequest, request, response);
		LoginAttempt attempt = new LoginAttempt(UUID.randomUUID().toString(), System.currentTimeMillis(),
				createStateFingerprint(authorizationRequest.getState()), requestOrigin(request),
				callbackOrigin(authorizationRequest));
		request.getSession(false).setAttribute(SESSION_ATTRIBUTE, attempt);
		logger.info(
				"OIDC 登录发起 instanceId={} attemptId={} origin={} callbackOrigin={} "
						+ "pendingAttemptReplaced={} previousAttemptId={} requestedSessionPresent={} "
						+ "requestedSessionValid={} sessionIdFromCookie={}",
				this.instanceId, attempt.attemptId(), attempt.startOrigin(), attempt.callbackOrigin(), previous != null,
				previous == null ? "none" : previous.attemptId(), request.getRequestedSessionId() != null,
				request.isRequestedSessionIdValid(), request.isRequestedSessionIdFromCookie());
	}

	@Override
	public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
			HttpServletResponse response) {
		HttpSession session = request.getSession(false);
		LoginAttempt attempt = findAttempt(session);
		OAuth2AuthorizationRequest authorizationRequest = this.authorizationRequestRepository
			.removeAuthorizationRequest(request, response);
		String lookupResult = lookupResult(request, session, attempt, authorizationRequest != null);
		request.setAttribute(REQUEST_ATTRIBUTE, new LoginLookup(attempt, lookupResult));
		if (authorizationRequest != null && session != null) {
			session.removeAttribute(SESSION_ATTRIBUTE);
		}
		logger.info("OIDC 登录回调 instanceId={} attemptId={} lookupResult={} origin={} startOrigin={} "
				+ "callbackOrigin={} sessionPresent={} requestedSessionPresent={} requestedSessionValid={} "
				+ "sessionIdFromCookie={} statePresent={} codePresent={} providerErrorPresent={} " + "elapsedMs={}",
				this.instanceId, attemptId(attempt), lookupResult, requestOrigin(request), startOrigin(attempt),
				attempt == null ? "unknown" : attempt.callbackOrigin(), session != null,
				request.getRequestedSessionId() != null, request.isRequestedSessionIdValid(),
				request.isRequestedSessionIdFromCookie(), request.getParameter("state") != null,
				request.getParameter("code") != null, request.getParameter("error") != null, elapsedMillis(attempt));
		return authorizationRequest;
	}

	/**
	 * 在身份加载、准入和会话固定攻击防护完成后记录成功结果。
	 * @param request 当前登录回调请求
	 */
	public void logAuthenticationSuccess(HttpServletRequest request) {
		LoginLookup lookup = findLookup(request);
		logger.info("OIDC 登录成功 instanceId={} attemptId={} lookupResult={} sessionPresent={} elapsedMs={}",
				this.instanceId, attemptId(lookup.attempt()), lookup.result(), request.getSession(false) != null,
				elapsedMillis(lookup.attempt()));
	}

	/**
	 * 在会话失效前记录失败上下文，仅输出异常类型和有界错误码，不输出异常原文或堆栈。
	 * @param request 当前登录回调请求
	 * @param exception 框架认证异常，原始消息可能含凭据或URL
	 */
	public void logAuthenticationFailure(HttpServletRequest request, AuthenticationException exception) {
		LoginLookup lookup = findLookup(request);
		String errorCode = exception instanceof OAuth2AuthenticationException oauthException
				? oauthException.getError().getErrorCode() : "authentication_failed";
		logger.warn(
				"OIDC 登录失败 instanceId={} attemptId={} lookupResult={} exceptionType={} causeType={} "
						+ "errorCode={} origin={} startOrigin={} sessionPresent={} requestedSessionPresent={} "
						+ "requestedSessionValid={} sessionIdFromCookie={} statePresent={} codePresent={} "
						+ "providerErrorPresent={} elapsedMs={}",
				this.instanceId, attemptId(lookup.attempt()), lookup.result(), exception.getClass().getSimpleName(),
				exception.getCause() == null ? "none" : exception.getCause().getClass().getSimpleName(),
				safeErrorCode(errorCode), requestOrigin(request), startOrigin(lookup.attempt()),
				request.getSession(false) != null, request.getRequestedSessionId() != null,
				request.isRequestedSessionIdValid(), request.isRequestedSessionIdFromCookie(),
				request.getParameter("state") != null, request.getParameter("code") != null,
				request.getParameter("error") != null, elapsedMillis(lookup.attempt()));
	}

	/**
	 * 只读取诊断属性，不创建或续建丢失的会话。
	 * @param session 已有会话，可为空
	 * @return 当前待处理快照，缺少时为空
	 */
	private LoginAttempt findAttempt(HttpSession session) {
		return session != null && session.getAttribute(SESSION_ATTRIBUTE) instanceof LoginAttempt attempt ? attempt
				: null;
	}

	/**
	 * 优先使用消费时快照；参数不完整导致未进入仓库时显式分类。
	 * @param request 当前请求
	 * @return 仅供日志使用的快照
	 */
	private LoginLookup findLookup(HttpServletRequest request) {
		if (request.getAttribute(REQUEST_ATTRIBUTE) instanceof LoginLookup lookup) {
			return lookup;
		}
		return new LoginLookup(findAttempt(request.getSession(false)), "NOT_PROCESSED");
	}

	/**
	 * 根据标准仓库实际结果及诊断快照分类，不改变原授权判定。
	 * @param request 当前请求
	 * @param session 当前会话，可为空
	 * @param attempt 诊断快照，可为空
	 * @param matched 标准仓库是否已匹配并消费请求
	 * @return 有界诊断分类
	 */
	private String lookupResult(HttpServletRequest request, HttpSession session, LoginAttempt attempt,
			boolean matched) {
		if (matched) {
			return "MATCHED";
		}
		if (session == null) {
			return "SESSION_MISSING";
		}
		if (request.getParameter("state") == null) {
			return "STATE_MISSING";
		}
		if (attempt == null) {
			return "NO_PENDING_ATTEMPT";
		}
		if (!MessageDigest.isEqual(attempt.stateFingerprint(), createStateFingerprint(request.getParameter("state")))) {
			return "STATE_MISMATCH";
		}
		return "REQUEST_NOT_FOUND";
	}

	/**
	 * 只为关联诊断生成不可逆摘要；不记录摘要，不将其作为授权凭据。
	 * @param state 框架生成或回调携带的state，缺少或超限时返回空摘要
	 * @return 固定长度摘要，输入无效时为空数组
	 */
	private byte[] createStateFingerprint(String state) {
		if (state == null || state.length() > 1024) {
			return new byte[0];
		}
		try {
			return MessageDigest.getInstance("SHA-256").digest(state.getBytes(StandardCharsets.UTF_8));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("运行环境缺少标准SHA-256算法", exception);
		}
	}

	/**
	 * 仅保留请求的协议、主机与端口，限制不可信Host长度和字符。
	 * @param request 当前请求
	 * @return 无路径、查询参数和用户信息的来源
	 */
	private String requestOrigin(HttpServletRequest request) {
		return safeOrigin(request.getScheme(), request.getServerName(), request.getServerPort());
	}

	/**
	 * 仅保留代码配置的回调主机，不输出可能包含参数的完整URL。
	 * @param authorizationRequest 标准授权请求
	 * @return 回调来源，无法解析时为unknown
	 */
	private String callbackOrigin(OAuth2AuthorizationRequest authorizationRequest) {
		try {
			URI uri = URI.create(authorizationRequest.getRedirectUri());
			return safeOrigin(uri.getScheme(), uri.getHost(), uri.getPort());
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			return "unknown";
		}
	}

	/**
	 * 将来源限制为无控制字符的有界描述，来源只用于日志，不参与跳转。
	 * @param scheme 协议
	 * @param host 主机
	 * @param port 端口，未指定时为-1
	 * @return 安全来源文本
	 */
	private String safeOrigin(String scheme, String host, int port) {
		String safeScheme = "https".equals(scheme) ? "https" : "http".equals(scheme) ? "http" : "unknown";
		String safeHost = host != null && host.matches("[-a-zA-Z0-9.:\\[\\]]{1,253}") ? host : "invalid-host";
		return safeScheme + "://" + safeHost + (port >= 0 && port <= 65535 ? ":" + port : "");
	}

	/**
	 * 限制可能来自身份平台的错误码，避免日志注入或无限长输出。
	 * @param code 框架错误码
	 * @return 有界安全错误码
	 */
	private String safeErrorCode(String code) {
		return code != null && ERROR_CODES.contains(code) ? code : "unrecognized_error";
	}

	/**
	 * 取得服务端随机诊断编号，不使用认证凭据作为日志关联键。
	 * @param attempt 快照，可为空
	 * @return 编号或unknown
	 */
	private String attemptId(LoginAttempt attempt) {
		return attempt == null ? "unknown" : attempt.attemptId();
	}

	/**
	 * 取得原始登录入口来源。
	 * @param attempt 快照，可为空
	 * @return 有界来源或unknown
	 */
	private String startOrigin(LoginAttempt attempt) {
		return attempt == null ? "unknown" : attempt.startOrigin();
	}

	/**
	 * 计算包含用户在身份平台停留时间的总耗时。
	 * @param attempt 快照，可为空
	 * @return 毫秒；没有快照时为-1
	 */
	private long elapsedMillis(LoginAttempt attempt) {
		return attempt == null ? -1 : Math.max(0, System.currentTimeMillis() - attempt.startedAt());
	}

	/**
	 * 同一会话最多一个诊断快照，不含可重用会话凭据；摘要不输出日志。
	 *
	 * @param attemptId 服务端随机编号
	 * @param startedAt 开始时间戳
	 * @param stateFingerprint 仅供匹配原因判断的state摘要
	 * @param startOrigin 发起来源
	 * @param callbackOrigin 配置回调来源
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record LoginAttempt(String attemptId, long startedAt, byte[] stateFingerprint, String startOrigin,
			String callbackOrigin) implements Serializable {
	}

	/**
	 * 回调消费前的请求级快照，用于后续成功或失败日志。
	 *
	 * @param attempt 原尝试，可能因缺少会话而为空
	 * @param result 查找结果
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record LoginLookup(LoginAttempt attempt, String result) {
	}

}
