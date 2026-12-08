package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import io.ontoaxis.access.service.impl.DefaultAuthorizationService;
import io.ontoaxis.platform.dto.AuthorizationSnapshotDTO;
import io.ontoaxis.platform.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.CurrentIdentityProvider;
import io.ontoaxis.platform.web.BusinessException;
import org.junit.jupiter.api.Test;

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
	void initializesAndReusesSnapshotWithinOneRequestThenRefreshesRevocation() {
		AtomicReference<Set<String>> permissions = new AtomicReference<>(Set.of("system:role:read"));
		AtomicInteger reads = new AtomicInteger();
		DefaultAuthorizationService execution = execution(permissions, reads);
		execution.initialize(IDENTITY);
		assertThat(execution.currentSnapshot().roles()).containsExactly("reader");
		assertThat(execution.currentPermissions()).containsExactly("system:role:read");
		assertThat(reads.get()).isEqualTo(1);
		permissions.set(Set.of());
		assertThat(execution.currentPermissions()).containsExactly("system:role:read");
		execution.clear();
		execution.initialize(IDENTITY);
		assertThat(execution.currentPermissions()).isEmpty();
		assertThat(reads.get()).isEqualTo(2);
		execution.clear();
	}

	@Test
	void usesSameSnapshotForAllOperationsAndRefreshesAtNextRequest() {
		AtomicReference<Set<String>> permissions = new AtomicReference<>(Set.of("system:role:create"));
		AtomicInteger reads = new AtomicInteger();
		DefaultAuthorizationService execution = execution(permissions, reads);
		execution.initialize(IDENTITY);
		permissions.set(Set.of());
		try {
			execution.checkPermission("system:role:create");
			assertThat(reads.get()).isEqualTo(1);
			assertThat(execution.currentPermissions()).containsExactly("system:role:create");
			execution.clear();
			execution.initialize(IDENTITY);
			assertThatThrownBy(() -> execution.checkPermission("system:role:create"))
				.isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.status()).isEqualTo(403));
			assertThat(reads.get()).isEqualTo(2);
			assertThat(execution.currentPermissions()).isEmpty();
		}
		finally {
			execution.clear();
		}
	}

	@Test
	void requestFilterRefreshesAndClearsContextForEveryAuthenticatedRequest() throws Exception {
		AtomicReference<Set<String>> permissions = new AtomicReference<>(Set.of("system:role:read"));
		AtomicInteger reads = new AtomicInteger();
		DefaultAuthorizationService execution = execution(permissions, reads);
		var idToken = new org.springframework.security.oauth2.core.oidc.OidcIdToken("test", java.time.Instant.now(),
				java.time.Instant.now().plusSeconds(60), Map.of("iss", IDENTITY.issuer(), "sub", IDENTITY.subject()));
		var user = new org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser(
				java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("OIDC_USER")),
				idToken);
		org.springframework.security.core.context.SecurityContextHolder.getContext()
			.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(user,
					"", user.getAuthorities()));
		var filter = new io.ontoaxis.access.security.AuthorizationContextFilter(execution);
		try {
			filter.doFilter(new org.springframework.mock.web.MockHttpServletRequest(),
					new org.springframework.mock.web.MockHttpServletResponse(), (request, response) -> {
						assertThat(execution.currentPermissions()).containsExactly("system:role:read");
						assertThat(execution.currentSnapshot().roles()).containsExactly("reader");
					});
			assertThat(reads.get()).isEqualTo(1);
			permissions.set(Set.of());
			filter.doFilter(new org.springframework.mock.web.MockHttpServletRequest(),
					new org.springframework.mock.web.MockHttpServletResponse(),
					(request, response) -> assertThat(execution.currentPermissions()).isEmpty());
			assertThat(reads.get()).isEqualTo(2);
		}
		finally {
			org.springframework.security.core.context.SecurityContextHolder.clearContext();
			execution.clear();
		}
	}

	@Test
	void failedLoginAuthorizationInvalidatesSavedAuthenticationSession() throws Exception {
		var initializer = mock(io.ontoaxis.platform.security.context.AuthorizationContextInitializer.class);
		org.mockito.Mockito.doThrow(new IllegalStateException("private-upstream-detail"))
			.when(initializer)
			.initialize(org.mockito.ArgumentMatchers.any());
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
		new io.ontoaxis.access.security.AuthorizationInitializingSuccessHandler(initializer, delegate,
				"/?loginError=authentication_failed")
			.onAuthenticationSuccess(request, response, authentication);
		assertThat(session.isInvalid()).isTrue();
		assertThat(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication())
			.isNull();
		assertThat(response.getRedirectedUrl()).isEqualTo("/?loginError=authentication_failed");
		org.mockito.Mockito.verify(initializer).clear();
		org.mockito.Mockito.verifyNoInteractions(delegate);
	}

	@Test
	void filterInitializationFailureDeniesAndClearsWithoutCallingBusinessChain() throws Exception {
		var initializer = mock(io.ontoaxis.platform.security.context.AuthorizationContextInitializer.class);
		org.mockito.Mockito.doThrow(new IllegalStateException("private-upstream-detail"))
			.when(initializer)
			.initialize(org.mockito.ArgumentMatchers.any());
		var user = mock(org.springframework.security.oauth2.core.oidc.user.OidcUser.class);
		when(user.getIssuer()).thenReturn(java.net.URI.create(IDENTITY.issuer()).toURL());
		when(user.getSubject()).thenReturn(IDENTITY.subject());
		org.springframework.security.core.context.SecurityContextHolder.getContext()
			.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(user,
					"", java.util.List.of()));
		var response = new org.springframework.mock.web.MockHttpServletResponse();
		try {
			new io.ontoaxis.access.security.AuthorizationContextFilter(initializer)
				.doFilter(new org.springframework.mock.web.MockHttpServletRequest(), response, (request, result) -> {
					throw new AssertionError("不得进入业务链");
				});
			assertThat(response.getStatus()).isEqualTo(503);
			assertThat(response.getContentAsString()).doesNotContain("private-upstream-detail");
			org.mockito.Mockito.verify(initializer).clear();
		}
		finally {
			org.springframework.security.core.context.SecurityContextHolder.clearContext();
		}
	}

	@Test
	void missingInitializerCannotCreateAnExecutableFilter() {
		assertThatThrownBy(() -> new io.ontoaxis.access.security.AuthorizationContextFilter(null))
			.isInstanceOf(NullPointerException.class);
	}

	@Test
	void anonymousRequestDoesNotLoadContextAndChainFailureStillClearsThreadState() throws Exception {
		var initializer = mock(io.ontoaxis.platform.security.context.AuthorizationContextInitializer.class);
		var filter = new io.ontoaxis.access.security.AuthorizationContextFilter(initializer);
		org.springframework.security.core.context.SecurityContextHolder.clearContext();
		assertThatThrownBy(() -> filter.doFilter(new org.springframework.mock.web.MockHttpServletRequest(),
				new org.springframework.mock.web.MockHttpServletResponse(), (request, response) -> {
					throw new jakarta.servlet.ServletException("business-failure");
				}))
			.isInstanceOf(jakarta.servlet.ServletException.class);
		org.mockito.Mockito.verify(initializer, org.mockito.Mockito.never())
			.initialize(org.mockito.ArgumentMatchers.any());
		org.mockito.Mockito.verify(initializer).clear();
	}

	@Test
	void sameSubjectFromAnotherIssuerCannotReuseEarlierIdentitySnapshot() {
		var identities = mock(CurrentIdentityProvider.class);
		var provider = mock(AuthorizationDataProvider.class);
		var other = new AuthenticatedIdentity("https://another.invalid", IDENTITY.subject(), "user");
		when(identities.getCurrentIdentity()).thenReturn(other);
		when(provider.loadAuthorization(IDENTITY))
			.thenReturn(new AuthorizationSnapshotDTO(IDENTITY, Set.of(), Set.of("read"), Map.of(), Map.of()));
		when(provider.loadAuthorization(other))
			.thenReturn(new AuthorizationSnapshotDTO(other, Set.of(), Set.of(), Map.of(), Map.of()));
		var execution = new DefaultAuthorizationService(provider, identities);
		try {
			execution.initialize(IDENTITY);
			assertThat(execution.currentPermissions()).isEmpty();
		}
		finally {
			execution.clear();
		}
	}

	private DefaultAuthorizationService execution(AtomicReference<Set<String>> permissions, AtomicInteger reads) {
		CurrentIdentityProvider identities = mock(CurrentIdentityProvider.class);
		when(identities.getCurrentIdentity()).thenReturn(IDENTITY);
		return new DefaultAuthorizationService(new AuthorizationDataProvider() {
			@Override
			public AuthorizationSnapshotDTO loadAuthorization(AuthenticatedIdentity identity) {
				reads.incrementAndGet();
				return new AuthorizationSnapshotDTO(identity, Set.of("reader"), permissions.get(), Map.of(), Map.of());
			}

		}, identities);
	}

}
