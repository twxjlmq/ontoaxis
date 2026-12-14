package io.ontoaxis.app;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityInitializationService;
import io.ontoaxis.core.security.identity.IdentityMappingService;
import io.ontoaxis.web.AdmittedOidcUserService;
import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 验证框架已验证身份在准入前登记，登记不授予访问权且故障不放行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class IdentityMappingTest {

	/**
	 * 首次无角色身份也能留下最小授权候选，而登录仍被拒绝。
	 */
	@Test
	void syncsIdentityBeforeAdmissionWithoutGrantingAccess() {
		var mappingService = mock(IdentityMappingService.class);
		var service = new AdmittedOidcUserService((issuer, subject) -> false, Optional.empty(),
				Optional.of(mappingService));
		assertThatThrownBy(() -> service.loadUser(request())).isInstanceOf(OAuth2AuthenticationException.class);
		verify(mappingService)
			.syncVerifiedIdentity(new AuthenticatedIdentity("https://idp.invalid", "new-sub", "新人", "测试姓名"));
	}

	/** 登录登记与首次初始化按顺序复用同一份已验证身份。 */
	@Test
	void sharesVerifiedIdentityBetweenMappingAndInitialization() {
		var mappingService = mock(IdentityMappingService.class);
		var initializer = mock(IdentityInitializationService.class);
		var service = new AdmittedOidcUserService((issuer, subject) -> true, Optional.of(initializer),
				Optional.of(mappingService));
		service.loadUser(request());
		var calls = inOrder(mappingService, initializer);
		var identity = org.mockito.ArgumentCaptor.forClass(AuthenticatedIdentity.class);
		calls.verify(mappingService).syncVerifiedIdentity(identity.capture());
		calls.verify(initializer).initializeIfEligible(same(identity.getValue()));
	}

	/**
	 * 登记失败不能继续建立会话，错误中不回显上游细节。
	 */
	@Test
	void refusesSessionWhenIdentityMappingFails() {
		var mappingService = mock(IdentityMappingService.class);
		doThrow(new IllegalStateException("private database detail")).when(mappingService).syncVerifiedIdentity(any());
		var service = new AdmittedOidcUserService((issuer, subject) -> true, Optional.empty(),
				Optional.of(mappingService));
		assertThatThrownBy(() -> service.loadUser(request())).isInstanceOfSatisfying(
				OAuth2AuthenticationException.class, exception -> assertThat(exception.getError().getErrorCode())
					.isEqualTo("identity_observation_unavailable"));
	}

	/** 姓名为空时采用昵称，姓名和昵称都缺失时保留空显示名称。 */
	@Test
	void resolvesNicknameAndMissingDisplayNameWithoutChangingIdentity() {
		var now = Instant.now();
		var claims = new java.util.HashMap<String, Object>(Map.of("iss", "https://idp.invalid", "sub", "new-sub",
				"preferred_username", "login", "name", "  ", "nickname", " 昵称 "));
		var token = new OidcIdToken("test", now, now.plusSeconds(60), claims);
		var user = new org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser(java.util.List.of(), token);
		assertThat(AuthenticatedIdentity.fromOidcUser(user))
			.isEqualTo(new AuthenticatedIdentity("https://idp.invalid", "new-sub", "login", "昵称"));
		claims.remove("nickname");
		token = new OidcIdToken("test", now, now.plusSeconds(60), claims);
		user = new org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser(java.util.List.of(), token);
		assertThat(AuthenticatedIdentity.fromOidcUser(user).displayName()).isEmpty();
	}

	/**
	 * @return 不调用远端UserInfo的最小已验证OIDC测试请求
	 */
	private OidcUserRequest request() {
		Instant now = Instant.now();
		var client = ClientRegistration.withRegistrationId("keycloak")
			.clientId("test")
			.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
			.redirectUri("http://localhost/login/oauth2/code/keycloak")
			.scope("openid")
			.authorizationUri("https://idp.invalid/auth")
			.tokenUri("https://idp.invalid/token")
			.jwkSetUri("https://idp.invalid/jwks")
			.issuerUri("https://idp.invalid")
			.build();
		var token = new OidcIdToken("test-id", now, now.plusSeconds(60),
				Map.of("iss", "https://idp.invalid", "sub", "new-sub", "preferred_username", "新人", "name", "测试姓名"));
		var access = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "test-access", now, now.plusSeconds(60),
				Set.of("openid"));
		return new OidcUserRequest(client, access, token);
	}

}
