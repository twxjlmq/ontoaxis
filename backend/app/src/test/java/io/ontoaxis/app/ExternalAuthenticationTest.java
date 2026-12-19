package io.ontoaxis.app;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import io.ontoaxis.access.dto.CredentialIdentityDTO;
import io.ontoaxis.access.security.ExternalAuthentication;
import io.ontoaxis.access.security.ExternalAuthenticationManager;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.MachineRoleProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import org.junit.jupiter.api.Test;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 通过临时签名密钥和本机公钥服务验证机器身份。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ExternalAuthenticationTest {

	private static final String ISSUER = "https://idp.invalid/realms/test";

	private static final String PERMISSION = "system:operation-type:read";

	/** 校验真实签名、目标服务、签发边界和逐请求的目录与业务授权。 */
	@Test
	void enforcesMachineIdentityAndLifetime() throws Exception {
		RSAKey signer = new RSAKeyGenerator(2048).keyID("key").generate();
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/certs", exchange -> {
			byte[] json = new JWKSet(signer.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, json.length);
			try (var stream = exchange.getResponseBody()) {
				stream.write(json);
			}
		});
		server.start();
		try {
			var login = ClientRegistration.withRegistrationId("keycloak")
				.clientId("web")
				.clientSecret("test-only")
				.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
				.tokenUri(ISSUER + "/token")
				.issuerUri(ISSUER)
				.jwkSetUri("http://127.0.0.1:" + server.getAddress().getPort() + "/certs")
				.build();
			var credentials = mock(CredentialService.class);
			var directory = mock(IdentityPlatformDirectory.class);
			var roles = mock(MachineRoleProvider.class);
			var admission = mock(RoleAdmissionLookup.class);
			var manager = new ExternalAuthenticationManager(credentials, directory, admission,
					mock(AuthorizationDataProvider.class), roles, new InMemoryClientRegistrationRepository(login),
					"ontoaxis-api");
			var identity = new AuthenticatedIdentity(ISSUER, "robot", "sync");
			var now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
			var mapping = new CredentialIdentityDTO("id", ISSUER, "robot", "reader", "sync", Set.of(PERMISSION),
					OffsetDateTime.ofInstant(now.minusSeconds(5), ZoneOffset.UTC), null, 0, Set.of(), Set.of());
			when(credentials.findMachine(ISSUER, "sync")).thenReturn(mapping);
			when(directory.issuer()).thenReturn(ISSUER);
			when(directory.getServiceAccountSubject("sync")).thenReturn("robot");
			when(roles.loadMachineAuthorization(identity, "reader")).thenReturn(new EffectiveAuthorizationDTO(identity,
					Set.of("reader"), Set.of(PERMISSION, "system:role:read"), Map.of(), Map.of()));
			var valid = token(signer, now, 300, Map.of());
			var authenticated = (ExternalAuthentication) manager.authenticate(valid);
			assertThat(authenticated.getCredentials()).isNull();
			assertThat(authenticated.authorization().permissions()).containsExactly(PERMISSION);
			for (var invalid : List.of(token(signer, now, 301, Map.of()),
					token(signer, now.minusSeconds(6), 300, Map.of()), token(signer, now.minusSeconds(4), 3, Map.of()),
					token(signer, now.plusSeconds(10), 120, Map.of()),
					token(signer, now, 300, Map.of("iss", "https://other.invalid")),
					token(signer, now, 300, Map.of("aud", List.of("web"))),
					token(signer, now, 300, Map.of("typ", "ID")), token(signer, now, 300, Map.of("sub", "another")),
					token(signer, now, 300, Map.of("azp", "other")),
					token(new RSAKeyGenerator(2048).keyID("key").generate(), now, 300, Map.of()))) {
				assertThatThrownBy(() -> manager.authenticate(invalid)).isInstanceOf(BadCredentialsException.class)
					.hasMessageNotContaining(invalid.getToken());
			}
			when(roles.loadMachineAuthorization(identity, "reader"))
				.thenReturn(new EffectiveAuthorizationDTO(identity, Set.of("reader"), Set.of(), Map.of(), Map.of()));
			assertThat(((ExternalAuthentication) manager.authenticate(valid)).authorization().permissions()).isEmpty();
			when(admission.isSuspended(ISSUER, "robot")).thenReturn(true);
			assertThatThrownBy(() -> manager.authenticate(valid)).isInstanceOf(BadCredentialsException.class);
			when(admission.isSuspended(ISSUER, "robot")).thenReturn(false);
			when(directory.getServiceAccountSubject("sync")).thenThrow(new IllegalStateException());
			assertThatThrownBy(() -> manager.authenticate(valid)).isInstanceOf(BadCredentialsException.class);
		}
		finally {
			server.stop(0);
		}
	}

	/** 用当前测试专属密钥签发机器 JWT。 */
	private BearerTokenAuthenticationToken token(RSAKey key, Instant issued, int duration,
			Map<String, Object> overrides) throws Exception {
		var claims = new JWTClaimsSet.Builder().issuer(ISSUER)
			.subject("robot")
			.audience("ontoaxis-api")
			.issueTime(Date.from(issued))
			.expirationTime(Date.from(issued.plusSeconds(duration)))
			.claim("typ", "Bearer")
			.claim("azp", "sync");
		overrides.forEach(claims::claim);
		var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
				claims.build());
		jwt.sign(new RSASSASigner(key));
		return new BearerTokenAuthenticationToken(jwt.serialize());
	}

}
