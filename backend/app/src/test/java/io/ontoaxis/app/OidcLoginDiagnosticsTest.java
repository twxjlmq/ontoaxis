package io.ontoaxis.app;

import io.ontoaxis.platform.security.login.OidcLoginDiagnostics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证OIDC诊断保持标准仓库语义，且日志不泄露认证凭据或不可信原文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@ExtendWith(OutputCaptureExtension.class)
class OidcLoginDiagnosticsTest {

	/**
	 * 匹配消费仍然一次性，诊断不改变state、nonce和PKCE属性。
	 * @param output 当前测试捕获的日志
	 */
	@Test
	void preservesStandardRequestAndOneTimeConsumption(CapturedOutput output) {
		var diagnostics = new OidcLoginDiagnostics();
		var request = request();
		var expected = authorization("secret-state");
		var response = new MockHttpServletResponse();
		diagnostics.saveAuthorizationRequest(expected, request, response);
		request.setParameter("state", "secret-state");
		request.setParameter("code", "secret-code");
		assertThat(diagnostics.loadAuthorizationRequest(request)).isSameAs(expected);
		assertThat(diagnostics.removeAuthorizationRequest(request, response)).isSameAs(expected);
		diagnostics.logAuthenticationSuccess(request);
		assertThat(diagnostics.loadAuthorizationRequest(request)).isNull();
		assertThat(output.getOut()).contains("lookupResult=MATCHED", "OIDC 登录成功", "elapsedMs=")
			.doesNotContain("secret-state", "secret-code", "secret-verifier", "secret-nonce", "secret-access-token");
		var replay = request();
		replay.setSession((MockHttpSession) request.getSession(false));
		replay.setParameter("state", "secret-state");
		assertThat(diagnostics.removeAuthorizationRequest(replay, response)).isNull();
		assertThat(output.getOut()).contains("lookupResult=NO_PENDING_ATTEMPT");
	}

	/**
	 * 无会话或无效旧Cookie不创建新会话，也不输出Cookie原值。
	 * @param output 当前测试捕获的日志
	 */
	@Test
	void diagnosesMissingSessionWithoutCreatingOne(CapturedOutput output) {
		var diagnostics = new OidcLoginDiagnostics();
		var request = request();
		request.setRequestedSessionId("secret-session-cookie");
		request.setRequestedSessionIdValid(false);
		request.setRequestedSessionIdFromCookie(true);
		request.setParameter("state", "secret-state");
		request.setParameter("code", "secret-code");
		assertThat(diagnostics.removeAuthorizationRequest(request, new MockHttpServletResponse())).isNull();
		diagnostics.logAuthenticationFailure(request,
				new OAuth2AuthenticationException("authorization_request_not_found"));
		assertThat(request.getSession(false)).isNull();
		assertThat(output.getOut())
			.contains("lookupResult=SESSION_MISSING", "requestedSessionPresent=true", "requestedSessionValid=false",
					"sessionIdFromCookie=true", "elapsedMs=-1")
			.doesNotContain("secret-session-cookie", "secret-state", "secret-code");
	}

	/**
	 * 重复发起只覆盖单个快照，旧state不消费新请求，并保留诊断关联编号。
	 * @param output 当前测试捕获的日志
	 */
	@Test
	void diagnosesReplacementAndStateMismatch(CapturedOutput output) {
		var diagnostics = new OidcLoginDiagnostics();
		var request = request();
		var response = new MockHttpServletResponse();
		diagnostics.saveAuthorizationRequest(authorization("secret-old-state"), request, response);
		var latest = authorization("secret-new-state");
		diagnostics.saveAuthorizationRequest(latest, request, response);
		request.setParameter("state", "secret-old-state");
		assertThat(diagnostics.removeAuthorizationRequest(request, response)).isNull();
		assertThat(output.getOut())
			.contains("pendingAttemptReplaced=true", "previousAttemptId=", "lookupResult=STATE_MISMATCH")
			.doesNotContain("secret-old-state", "secret-new-state");
		request.setParameter("state", "secret-new-state");
		assertThat(diagnostics.loadAuthorizationRequest(request)).isSameAs(latest);
	}

	/**
	 * 无state和超长state只形成有限诊断，不能错误消费授权请求。
	 * @param output 当前测试捕获的日志
	 */
	@Test
	void diagnosesMissingAndOversizedState(CapturedOutput output) {
		var diagnostics = new OidcLoginDiagnostics();
		var request = request();
		var response = new MockHttpServletResponse();
		diagnostics.saveAuthorizationRequest(authorization("secret-state"), request, response);
		assertThat(diagnostics.removeAuthorizationRequest(request, response)).isNull();
		request.setParameter("state", "x".repeat(2048));
		assertThat(diagnostics.removeAuthorizationRequest(request, response)).isNull();
		assertThat(output.getOut()).contains("lookupResult=STATE_MISSING", "lookupResult=STATE_MISMATCH")
			.doesNotContain("x".repeat(100));
	}

	/**
	 * 参数不完整导致未进仓库时不虚构匹配结果，异常消息与Host不可进入日志。
	 * @param output 当前测试捕获的日志
	 */
	@Test
	void sanitizesFailureAndUntrustedOrigin(CapturedOutput output) {
		var diagnostics = new OidcLoginDiagnostics();
		var request = request();
		request.setServerName("evil\r\nsecret-injected-host");
		request.setParameter("code", "secret-code");
		request.setParameter("error", "secret-provider-error");
		var cause = new IllegalStateException("https://idp.invalid/token?secret-access-token");
		var exception = new OAuth2AuthenticationException(new OAuth2Error("secret-provider-error"),
				"secret-exception-message", cause);
		diagnostics.logAuthenticationFailure(request, exception);
		assertThat(output.getOut())
			.contains("lookupResult=NOT_PROCESSED", "errorCode=unrecognized_error", "origin=http://invalid-host:5175",
					"causeType=IllegalStateException", "providerErrorPresent=true")
			.doesNotContain("secret-injected-host", "secret-code", "secret-provider-error", "secret-access-token",
					"secret-exception-message");
		assertThat(request.getSession(false)).isNull();
	}

	/** 标准仓库存在请求但没有诊断快照时仍正常消费，支持升级期间的已有会话。 */
	@Test
	void doesNotRequireDiagnosticMetadataForAuthentication() {
		var request = request();
		var response = new MockHttpServletResponse();
		var expected = authorization("secret-state");
		new HttpSessionOAuth2AuthorizationRequestRepository().saveAuthorizationRequest(expected, request, response);
		request.setParameter("state", "secret-state");
		assertThat(new OidcLoginDiagnostics().removeAuthorizationRequest(request, response)).isSameAs(expected);
	}

	/** null保存遵守标准仓库删除语义，不额外创建会话。 */
	@Test
	void preservesNullSaveSemantics() {
		var request = request();
		var diagnostics = new OidcLoginDiagnostics();
		diagnostics.saveAuthorizationRequest(null, request, new MockHttpServletResponse());
		assertThat(request.getSession(false)).isNull();
	}

	/**
	 * 诊断存在但标准请求已被消费时明确记录，不根据摘要恢复登录请求。
	 * @param output 当前测试捕获的日志
	 */
	@Test
	void diagnosesMissingStoredRequest(CapturedOutput output) {
		var diagnostics = new OidcLoginDiagnostics();
		var request = request();
		var response = new MockHttpServletResponse();
		diagnostics.saveAuthorizationRequest(authorization("secret-state"), request, response);
		request.setParameter("state", "secret-state");
		new HttpSessionOAuth2AuthorizationRequestRepository().removeAuthorizationRequest(request, response);
		assertThat(diagnostics.removeAuthorizationRequest(request, response)).isNull();
		assertThat(output.getOut()).contains("lookupResult=REQUEST_NOT_FOUND").doesNotContain("secret-state");
	}

	/**
	 * 创建带敏感标记的标准请求，便于断言日志没有泄漏。
	 * @param state 登录关联参数
	 * @return 含nonce和PKCE的框架请求
	 */
	private OAuth2AuthorizationRequest authorization(String state) {
		return OAuth2AuthorizationRequest.authorizationCode()
			.authorizationUri("https://idp.invalid/auth")
			.clientId("test-client")
			.redirectUri("http://localhost:8082/login/oauth2/code/keycloak")
			.state(state)
			.attributes(values -> values.put("code_verifier", "secret-verifier"))
			.additionalParameters(values -> values.put("nonce", "secret-nonce"))
			.build();
	}

	/**
	 * 创建不包含会话的前端代理请求。
	 * @return localhost测试请求
	 */
	private MockHttpServletRequest request() {
		var request = new MockHttpServletRequest();
		request.setScheme("http");
		request.setServerName("localhost");
		request.setServerPort(5175);
		return request;
	}

}
