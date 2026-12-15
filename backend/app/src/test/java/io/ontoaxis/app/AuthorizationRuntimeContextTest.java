package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import io.ontoaxis.access.service.impl.DefaultAuthorizationService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证运行时请求快照复用、请求结束撤权刷新与统一操作判定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AuthorizationRuntimeContextTest {

	private static final AuthenticatedIdentity IDENTITY = new AuthenticatedIdentity("https://idp.invalid", "subject",
			"user");

	@Test
	void authorizationExecutionDependsOnlyOnDataAndIdentityContracts() {
		assertThat(DefaultAuthorizationService.class.getDeclaredConstructors()).singleElement()
			.satisfies(constructor -> assertThat(constructor.getParameterTypes())
				.containsExactly(AuthorizationDataProvider.class, CurrentIdentityProvider.class));
	}

	@Test
	void authorizationDataContractContainsOnlySnapshotReading() {
		assertThat(AuthorizationDataProvider.class.getDeclaredMethods()).extracting(java.lang.reflect.Method::getName)
			.containsExactly("loadAuthorization");
	}

	@Test
	void loadsOnFirstUseAndRefreshesRevocationOnNextRequest() {
		AtomicReference<Set<String>> permissions = new AtomicReference<>(Set.of("system:role:read"));
		AtomicInteger reads = new AtomicInteger();
		DefaultAuthorizationService execution = execution(permissions, reads);
		inRequest(() -> {
			assertThat(reads.get()).isZero();
			assertThat(execution.currentAuthorization().roles()).containsExactly("reader");
			permissions.set(Set.of());
			execution.checkPermission("system:role:read");
			assertThat(reads.get()).isEqualTo(1);
		});
		inRequest(() -> {
			assertThatThrownBy(() -> execution.checkPermission("system:role:read"))
				.isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.status()).isEqualTo(403));
			assertThat(execution.currentPermissions()).isEmpty();
			assertThat(reads.get()).isEqualTo(2);
		});
	}

	@Test
	void failedLoginAuthorizationInvalidatesSavedAuthenticationSession() throws Exception {
		var provider = mock(AuthorizationDataProvider.class);
		when(provider.loadAuthorization(org.mockito.ArgumentMatchers.any()))
			.thenThrow(new IllegalStateException("private-upstream-detail"));
		var request = new org.springframework.mock.web.MockHttpServletRequest();
		var session = (org.springframework.mock.web.MockHttpSession) request.getSession();
		var response = new org.springframework.mock.web.MockHttpServletResponse();
		var user = mock(org.springframework.security.oauth2.core.oidc.user.OidcUser.class);
		when(user.getIssuer()).thenReturn(java.net.URI.create(IDENTITY.issuer()).toURL());
		when(user.getSubject()).thenReturn(IDENTITY.subject());
		var authentication = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(user,
				"", java.util.List.of());
		org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(authentication);
		var delegate = mock(org.springframework.security.web.authentication.AuthenticationSuccessHandler.class);
		var events = new java.util.ArrayList<Object>();
		new io.ontoaxis.access.security.AuthorizationValidatingSuccessHandler(provider, delegate,
				"/?loginError=authentication_failed", events::add)
			.onAuthenticationSuccess(request, response, authentication);
		assertThat(events).singleElement()
			.isInstanceOfSatisfying(io.ontoaxis.core.dto.ChangeAuditLogDTO.class, event -> {
				assertThat(event.operation()).isEqualTo("AUTHORIZATION_FAILURE");
				assertThat(event.actor().subject()).isEqualTo(IDENTITY.subject());
				assertThat(event.toString()).doesNotContain("private-upstream-detail");
			});
		assertThat(session.isInvalid()).isTrue();
		assertThat(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication())
			.isNull();
		assertThat(response.getRedirectedUrl()).isEqualTo("/?loginError=authentication_failed");
		org.mockito.Mockito.verifyNoInteractions(delegate);
	}

	@Test
	void authorizationLookupFailureDeniesAndKeepsUpstreamDetailPrivate() {
		var provider = mock(AuthorizationDataProvider.class);
		var identityProvider = mock(CurrentIdentityProvider.class);
		when(identityProvider.getCurrentIdentity()).thenReturn(IDENTITY);
		when(provider.loadAuthorization(IDENTITY)).thenThrow(new IllegalStateException("private-upstream-detail"));
		var authorization = new DefaultAuthorizationService(provider, identityProvider);
		inRequest(() -> assertThatThrownBy(() -> authorization.checkPermission("system:role:read"))
			.isInstanceOfSatisfying(BusinessException.class, failure -> {
				assertThat(failure.status()).isEqualTo(503);
				assertThat(failure.getMessage()).doesNotContain("private-upstream-detail");
			}));
	}

	@Test
	void sameSubjectFromAnotherIssuerCannotReuseEarlierIdentitySnapshot() {
		var identities = mock(CurrentIdentityProvider.class);
		var provider = mock(AuthorizationDataProvider.class);
		var other = new AuthenticatedIdentity("https://another.invalid", IDENTITY.subject(), "user");
		when(identities.getCurrentIdentity()).thenReturn(IDENTITY, other);
		when(provider.loadAuthorization(IDENTITY))
			.thenReturn(new EffectiveAuthorizationDTO(IDENTITY, Set.of(), Set.of("read"), Map.of(), Map.of()));
		when(provider.loadAuthorization(other))
			.thenReturn(new EffectiveAuthorizationDTO(other, Set.of(), Set.of(), Map.of(), Map.of()));
		var execution = new DefaultAuthorizationService(provider, identities);
		inRequest(() -> {
			assertThat(execution.currentPermissions()).containsExactly("read");
			assertThat(execution.currentPermissions()).isEmpty();
		});
	}

	/**
	 * @param action 使用 Spring MVC 请求属性的测试操作
	 */
	private void inRequest(Runnable action) {
		var request = new ServletRequestAttributes(new MockHttpServletRequest());
		RequestContextHolder.setRequestAttributes(request);
		try {
			action.run();
		}
		finally {
			RequestContextHolder.resetRequestAttributes();
			request.requestCompleted();
		}
	}

	private DefaultAuthorizationService execution(AtomicReference<Set<String>> permissions, AtomicInteger reads) {
		CurrentIdentityProvider identities = mock(CurrentIdentityProvider.class);
		when(identities.getCurrentIdentity()).thenReturn(IDENTITY);
		return new DefaultAuthorizationService(new AuthorizationDataProvider() {
			@Override
			public EffectiveAuthorizationDTO loadAuthorization(AuthenticatedIdentity identity) {
				reads.incrementAndGet();
				return new EffectiveAuthorizationDTO(identity, Set.of("reader"), permissions.get(), Map.of(), Map.of());
			}

		}, identities);
	}

}
