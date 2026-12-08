package io.ontoaxis.access.integration.keycloak;

import io.ontoaxis.platform.security.identity.IdentityPlatformDirectory;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

import com.sun.net.httpserver.HttpServer;
import io.ontoaxis.access.config.IdentityPlatformProperties;
import io.ontoaxis.platform.web.BusinessException;
import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证目录缺省、分页与不可信ID均失败关闭。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class KeycloakIdentityPlatformDirectoryTest {

	private String scenario = "";

	@Test
	void configurationStartsWithoutOAuthClientRepository() {
		new org.springframework.boot.test.context.runner.ApplicationContextRunner()
			.withUserConfiguration(io.ontoaxis.access.config.IdentityPlatformConfiguration.class)
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context)
					.hasSingleBean(io.ontoaxis.platform.security.identity.IdentityPlatformDirectory.class);
				assertThatThrownBy(
						context.getBean(io.ontoaxis.platform.security.identity.IdentityPlatformDirectory.class)::issuer)
					.isInstanceOf(BusinessException.class)
					.extracting("status")
					.isEqualTo(503);
			});
	}

	@Test
	void missingConfigurationFailsClosed() {
		var directory = new KeycloakIdentityPlatformDirectory(new IdentityPlatformProperties(), Optional.empty());
		assertThatThrownBy(directory::issuer).isInstanceOf(BusinessException.class).extracting("status").isEqualTo(503);
	}

	@Test
	void oversizedPageRejectedBeforeNetwork() {
		var directory = new KeycloakIdentityPlatformDirectory(new IdentityPlatformProperties(), Optional.empty());
		assertThatThrownBy(() -> directory.findUsers("", 1, 101)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void pathTraversalRejectedBeforeNetwork() {
		var directory = new KeycloakIdentityPlatformDirectory(new IdentityPlatformProperties(), Optional.empty());
		assertThatThrownBy(() -> directory.getUser("../admin")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void readsUsersAndDirectMembershipThroughRealHttp() throws Exception {
		withServer(false, directory -> {
			assertThat(directory.findUsers("alice", 1, 20).total()).isEqualTo(1);
			assertThat(directory.getUser("u").enabled()).isTrue();
			assertThat(directory.findUserDepartmentIds("u")).containsExactly("child");
			assertThat(directory.findDepartments(null)).extracting("id").containsExactly("root");
			assertThat(directory.findDepartmentAndDescendantIds(Set.of("root"))).containsExactlyInAnyOrder("root",
					"child");
			assertThatThrownBy(() -> directory.getDepartment("outside")).isInstanceOf(BusinessException.class)
				.extracting("status")
				.isEqualTo(404);
			assertThatThrownBy(() -> directory.getUser("missing")).isInstanceOf(BusinessException.class)
				.extracting("status")
				.isEqualTo(404);
		});
	}

	@Test
	void remoteFailuresDoNotExposeResponseBody() throws Exception {
		withServer(true,
				directory -> assertThatThrownBy(() -> directory.getUser("u")).isInstanceOf(BusinessException.class)
					.hasMessageNotContaining("SECRET_RESPONSE")
					.extracting("status")
					.isEqualTo(503));
	}

	@Test
	void oversizedChildrenAreRejectedRatherThanTruncated() throws Exception {
		this.scenario = "overflow";
		withServer(false,
				directory -> assertThatThrownBy(() -> directory.findDepartments("root"))
					.isInstanceOf(BusinessException.class)
					.extracting("status")
					.isEqualTo(422));
	}

	@Test
	void cyclicChildrenAreRejected() throws Exception {
		this.scenario = "cycle";
		withServer(false,
				directory -> assertThatThrownBy(() -> directory.findDepartmentAndDescendantIds(Set.of("root")))
					.isInstanceOf(BusinessException.class)
					.extracting("status")
					.isEqualTo(503));
	}

	@Test
	void unavailableDepartmentDoesNotBecomeNotFound() throws Exception {
		withServer(true,
				directory -> assertThatThrownBy(() -> directory.getDepartment("child"))
					.isInstanceOf(BusinessException.class)
					.extracting("status")
					.isEqualTo(503));
	}

	@Test
	void nestedOperationHonorsExpiredTotalBudget() throws Exception {
		withServer(false, directory -> {
			try {
				var field = KeycloakIdentityPlatformDirectory.class.getDeclaredField("operationDeadline");
				field.setAccessible(true);
				@SuppressWarnings("unchecked")
				ThreadLocal<Long> deadline = (ThreadLocal<Long>) field.get(directory);
				deadline.set(System.nanoTime() - 1);
				try {
					assertThatThrownBy(() -> directory.getUser("u")).isInstanceOf(BusinessException.class)
						.extracting("status")
						.isEqualTo(503);
				}
				finally {
					deadline.remove();
				}
				assertThat(directory.getUser("u").enabled()).isTrue();
			}
			catch (ReflectiveOperationException exception) {
				throw new AssertionError(exception);
			}
		});
	}

	/** 使用真实HTTP和独立client_credentials验证令牌、查询与根限制。 */
	private void withServer(boolean fail, java.util.function.Consumer<KeycloakIdentityPlatformDirectory> assertions)
			throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			String path = exchange.getRequestURI().getPath();
			String body = "[]";
			int status = 200;
			if (path.endsWith("/token")) {
				body = "{\"access_token\":\"directory-token\",\"token_type\":\"Bearer\",\"expires_in\":300}";
			}
			else {
				if (!"Bearer directory-token".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
					status = 401;
				}
				if (fail) {
					status = 503;
					body = "SECRET_RESPONSE";
				}
				else if (path.endsWith("/users/count")) {
					body = "1";
				}
				else if (path.endsWith("/users")) {
					body = "[{\"id\":\"u\",\"username\":\"alice\",\"enabled\":true}]";
				}
				else if (path.endsWith("/users/u")) {
					body = "{\"id\":\"u\",\"username\":\"alice\",\"enabled\":true}";
				}
				else if (path.endsWith("/users/missing")) {
					status = 404;
				}
				else if (path.endsWith("/users/u/groups")) {
					body = "[{\"id\":\"child\"},{\"id\":\"outside\"}]";
				}
				else if (path.endsWith("/groups/root")) {
					body = "{\"id\":\"root\",\"name\":\"公司\",\"path\":\"/公司\"}";
				}
				else if (path.endsWith("/groups/child")) {
					body = "{\"id\":\"child\",\"parentId\":\"root\",\"name\":\"部门\",\"path\":\"/公司/部门\"}";
				}
				else if (path.endsWith("/groups/outside")) {
					body = "{\"id\":\"outside\",\"name\":\"外部\",\"path\":\"/外部\"}";
				}
				else if (path.endsWith("/groups/root/children")) {
					body = "[{\"id\":\"child\",\"parentId\":\"root\",\"name\":\"部门\",\"path\":\"/公司/部门\"}]";
				}
			}
			if (!fail && path.endsWith("/groups/root/children") && "overflow".equals(this.scenario)) {
				body = "[" + String.join(",",
						java.util.Collections.nCopies(501, "{\"id\":\"child\",\"parentId\":\"root\"}")) + "]";
			}
			if (!fail && path.endsWith("/groups/child/children") && "cycle".equals(this.scenario)) {
				body = "[{\"id\":\"child\",\"parentId\":\"child\"}]";
			}
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(status, bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();
		try {
			String issuer = "http://127.0.0.1:" + server.getAddress().getPort() + "/realms/test";
			var login = registration("keycloak", "login", "login-secret", issuer);
			var reader = registration("keycloak-directory", "reader", "reader-secret", issuer);
			var properties = new IdentityPlatformProperties();
			properties.setRootGroupId("root");
			var directory = new KeycloakIdentityPlatformDirectory(properties,
					Optional.of(new InMemoryClientRegistrationRepository(login, reader)));
			assertions.accept(directory);
		}
		finally {
			server.stop(0);
		}
	}

	/** 创建不依赖发现网络的明确测试注册。 */
	private ClientRegistration registration(String id, String client, String secret, String issuer) {
		return ClientRegistration.withRegistrationId(id)
			.clientId(client)
			.clientSecret(secret)
			.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
			.tokenUri(issuer + "/protocol/openid-connect/token")
			.issuerUri(issuer)
			.build();
	}

}
