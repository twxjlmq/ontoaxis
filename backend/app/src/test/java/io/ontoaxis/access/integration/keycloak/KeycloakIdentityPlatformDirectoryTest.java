package io.ontoaxis.access.integration.keycloak;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

import com.sun.net.httpserver.HttpServer;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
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
				assertThat(context).hasSingleBean(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class);
				assertThatThrownBy(
						context.getBean(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class)::issuer)
					.isInstanceOf(BusinessException.class)
					.extracting("status")
					.isEqualTo(503);
			});
	}

	@Test
	void missingConfigurationFailsClosed() {
		var directory = new KeycloakIdentityPlatformDirectory(Optional.empty());
		assertThatThrownBy(directory::issuer).isInstanceOf(BusinessException.class).extracting("status").isEqualTo(503);
	}

	@Test
	void oversizedPageRejectedBeforeNetwork() {
		var directory = new KeycloakIdentityPlatformDirectory(Optional.empty());
		assertThatThrownBy(() -> directory.findUsers("", 1, 101)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void pathTraversalRejectedBeforeNetwork() {
		var directory = new KeycloakIdentityPlatformDirectory(Optional.empty());
		assertThatThrownBy(() -> directory.getUser("../admin")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void readsUsersAndDirectMembershipThroughRealHttp() throws Exception {
		withServer(false, directory -> {
			assertThat(directory.findUsers("alice", 1, 20).total()).isEqualTo(1);
			assertThat(directory.getUser("u").enabled()).isTrue();
			assertThat(directory.findUserDepartmentIds("u")).containsExactlyInAnyOrder("child", "outside");
			var roots = directory.findDepartments(null);
			assertThat(roots).extracting("id").containsExactly("root", "outside");
			assertThat(roots).extracting("hasChildren").containsExactly(true, false);
			assertThat(directory.findDepartments("root")).extracting("id").containsExactly("child");
			assertThat(directory.getDepartment("outside").parentId()).isNull();
			assertThat(directory.findDepartmentAndDescendantIds(Set.of("root"))).containsExactlyInAnyOrder("root",
					"child");
			assertThatThrownBy(() -> directory.getDepartment("missing")).isInstanceOf(BusinessException.class)
				.extracting("status")
				.isEqualTo(404);
			assertThatThrownBy(() -> directory.getUser("missing")).isInstanceOf(BusinessException.class)
				.extracting("status")
				.isEqualTo(404);
		});
	}

	/** 角色范围只读取直属成员，成员候选的下级展开不能扩大授权。 */
	@Test
	void readsOnlyActiveDirectUsersForDataScope() throws Exception {
		this.scenario = "subtree";
		withServer(false, directory -> {
			assertThat(directory.findDepartmentMemberIds("root")).containsExactly("u");
			assertThat(directory.findDepartmentMemberIds("child")).containsExactlyInAnyOrder("u", "u2");
			assertThat(directory.findDepartmentMemberIds("outside")).isEmpty();
			assertThatThrownBy(() -> directory.findDepartmentMemberIds("../root"))
				.isInstanceOf(IllegalArgumentException.class);
			this.scenario = "scope";
			assertThat(directory.findDepartmentMemberIds("root")).hasSize(101)
				.contains("last")
				.doesNotContain("disabled", "machine");
		});
	}

	/** 不能用部分结果或未知启用状态授权。 */
	@Test
	void rejectsIncompleteMemberReads() throws Exception {
		withServer(false, directory -> {
			for (String scenario : java.util.List.of("missing-state", "second-page-error", "too-many")) {
				this.scenario = scenario;
				assertThatThrownBy(() -> directory.findDepartmentMemberIds("root"))
					.isInstanceOf(BusinessException.class)
					.extracting("status")
					.isIn(422, 503);
			}
		});
	}

	@Test
	void pagesDirectMembersAndRejectsUnknownDepartments() throws Exception {
		withServer(false, directory -> {
			var page = directory.findMemberCandidates("", "child", 2, 1);
			assertThat(page.getContent()).extracting("id").containsExactly("u2");
			assertThat(page.hasNext()).isTrue();
			assertThat(directory.findMemberCandidates("alice", null, 1, 20).getContent()).extracting("id")
				.containsExactly("u");
			assertThatThrownBy(() -> directory.findMemberCandidates("", "missing", 1, 20))
				.isInstanceOf(BusinessException.class)
				.extracting("status")
				.isEqualTo(404);
			assertThatThrownBy(() -> directory.findMemberCandidates("alice", "child", 1, 20))
				.isInstanceOf(IllegalArgumentException.class);
		});
	}

	@Test
	void pagesUniqueMembersAcrossAllDepartmentLevels() throws Exception {
		this.scenario = "subtree";
		withServer(false, directory -> {
			var first = directory.findMemberCandidates("", "root", 1, 2);
			assertThat(first.getContent()).extracting("id").containsExactly("u", "u2");
			assertThat(first.hasNext()).isTrue();
			var last = directory.findMemberCandidates("", "root", 2, 2);
			assertThat(last.getContent()).extracting("id").containsExactly("u3");
			assertThat(last.hasNext()).isFalse();
			assertThat(directory.findMemberCandidates("", "outside", 1, 20).getContent()).isEmpty();
		});
	}

	@Test
	void continuesPastAFullMemberBatchBeforeReadingTheNextGroup() throws Exception {
		this.scenario = "large";
		withServer(false, directory -> {
			var page = directory.findMemberCandidates("", "root", 2, 100);
			assertThat(page.getContent()).extracting("id").containsExactly("last", "child-user");
			assertThat(page.hasNext()).isFalse();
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

	/** 独立服务账号只允许绑定已验证的机密客户端。 */
	@Test
	void resolvesDedicatedServiceAccount() throws Exception {
		withServer(false, directory -> {
			assertThat(directory.getServiceAccountSubject("sync")).isEqualTo("robot");
			assertThat(directory.findMachineClients("syn", 1, 20).getContent()).containsExactly("sync");
			assertThat(directory.findMachineClients("public", 1, 20).getContent()).isEmpty();
			assertThat(directory.findMachineClients("interactive", 1, 20).getContent()).isEmpty();
			for (String id : java.util.List.of("login", "reader", "public", "interactive", "unknown", "mismatch",
					"../admin")) {
				assertThatThrownBy(() -> directory.getServiceAccountSubject(id)).isInstanceOf(BusinessException.class);
			}
		});
	}

	/** 使用真实HTTP和独立client_credentials验证令牌和多棵部门树。 */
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
				else if (path.endsWith("/clients")) {
					String query = exchange.getRequestURI().getQuery();
					String client = query.contains("public") ? "public" : query.contains("interactive") ? "interactive"
							: query.contains("mismatch") ? "mismatch" : "sync";
					body = """
							[{"id":"%s","clientId":"%s","protocol":"openid-connect","enabled":true,"serviceAccountsEnabled":true,"publicClient":%s,"standardFlowEnabled":%s,"implicitFlowEnabled":false,"directAccessGrantsEnabled":false}]
							"""
						.formatted(client.equals("mismatch") ? "c2" : "c1", client, client.equals("public"),
								client.equals("interactive"));
				}
				else if (path.endsWith("/clients/c1/service-account-user")) {
					body = """
							{"id":"robot","enabled":true,"username":"service-account-sync"}
							""";
				}
				else if (path.endsWith("/clients/c2/service-account-user")) {
					body = """
							{"id":"robot","enabled":true,"username":"service-account-sync","serviceAccountClientId":"sync"}
							""";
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
				else if (path.endsWith("/groups") && !path.contains("/users/")) {
					body = """
							[{"id":"root","name":"公司","path":"/公司","subGroupCount":1},
							 {"id":"outside","name":"外部","path":"/外部","subGroupCount":0}]
							""";
				}
				else if (path.contains("/groups/missing")) {
					status = 404;
				}
				else if (path.endsWith("/groups/child/members")
						&& exchange.getRequestURI().getQuery().contains("first=1&max=2")) {
					body = """
							[{"id":"u2","username":"bob","enabled":true},{"id":"u3","username":"carol","enabled":true}]
							""";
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
			if ("large".equals(this.scenario) && path.endsWith("/groups/root/members")) {
				body = exchange.getRequestURI().getQuery().contains("first=0&")
						? java.util.stream.IntStream.range(0, 100)
							.mapToObj(i -> "{\"id\":\"u" + i + "\"}")
							.collect(java.util.stream.Collectors.joining(",", "[", "]"))
						: "[{\"id\":\"last\",\"username\":\"last\"}]";
			}
			if ("large".equals(this.scenario) && path.endsWith("/groups/child/members")) {
				body = "[{\"id\":\"u0\"},{\"id\":\"child-user\",\"username\":\"child\"}]";
			}
			if (path.endsWith("/groups/root/members")) {
				if ("missing-state".equals(this.scenario)) {
					body = "[{\"id\":\"unknown\"}]";
				}
				else if (java.util.Set.of("scope", "second-page-error", "too-many").contains(this.scenario)) {
					if ("too-many".equals(this.scenario) || exchange.getRequestURI().getQuery().contains("first=0&")) {
						body = java.util.stream.IntStream.range(0, 100)
							.mapToObj(i -> "{\"id\":\"u" + i + "\",\"username\":\"u" + i + "\",\"enabled\":true}")
							.collect(java.util.stream.Collectors.joining(",", "[", "]"));
					}
					else if ("second-page-error".equals(this.scenario)) {
						status = 503;
					}
					else {
						body = """
								[{"id":"last","username":"last","enabled":true},{"id":"disabled","enabled":false},
								{"id":"robot","username":"service-account-sync","enabled":true},
								{"id":"machine","enabled":true,"serviceAccountClientId":"client"}]
								""";
					}
				}
			}
			if ("subtree".equals(this.scenario)) {
				if (path.endsWith("/groups/child/children")) {
					body = "[{\"id\":\"team\",\"parentId\":\"child\",\"subGroupCount\":0}]";
				}
				else if (path.endsWith("/groups/root/members")) {
					body = "[{\"id\":\"u\",\"username\":\"alice\",\"enabled\":true}]";
				}
				else if (path.endsWith("/groups/child/members")) {
					body = """
							[{"id":"u","username":"alice","enabled":true},{"id":"u2","username":"bob","enabled":true}]
							""";
				}
				else if (path.endsWith("/groups/team/members")) {
					body = "[{\"id\":\"u3\",\"username\":\"carol\",\"enabled\":true}]";
				}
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
			var directory = new KeycloakIdentityPlatformDirectory(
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
