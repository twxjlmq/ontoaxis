package io.ontoaxis.app;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityInitializationService;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.endpoint.OAuth2ClientCredentialsGrantRequest;
import org.springframework.security.oauth2.client.endpoint.RestClientClientCredentialsTokenResponseClient;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 使用隔离 Keycloak 与 PostgreSQL 验证服务账号、真实令牌及应用过滤链。显式指定本用例时执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
@SpringBootTest(classes = OntoAxisApplication.class, properties = { "spring.config.location=classpath:openapi.yaml",
		"spring.ai.mcp.server.enabled=true", "spring.ai.mcp.server.protocol=STATELESS",
		"spring.ai.mcp.server.type=SYNC", "spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.open-in-view=false",
		"ontoaxis.system.initialization.enabled=true", "ontoaxis.system.initialization.admin-username=ontoaxis" })
class KeycloakCredentialIT {

	private static final String DIRECTORY_SECRET = UUID.randomUUID().toString();

	private static final String MACHINE_SECRET = UUID.randomUUID().toString();

	private static final String WEB_SECRET = UUID.randomUUID().toString();

	private static final String REALM = """
			{
			  "realm":"isolated","enabled":true,"accessTokenLifespan":300,
			  "clients":[
			    {"clientId":"directory","secret":"%s","enabled":true,"standardFlowEnabled":false,
			     "serviceAccountsEnabled":true,"defaultClientScopes":["basic","roles","kc-admin-api"]},
			    {"clientId":"sync","secret":"%s","enabled":true,"standardFlowEnabled":false,
			     "directAccessGrantsEnabled":false,"implicitFlowEnabled":false,"serviceAccountsEnabled":true,
			     "protocolMappers":[{"name":"api","protocol":"openid-connect","protocolMapper":"oidc-audience-mapper",
			       "config":{"included.custom.audience":"ontoaxis-api","access.token.claim":"true"}}]}
			  ],
			  "groups":[{"name":"engineering","subGroups":[{"name":"backend"}]}],
			  "users":[
			    {"username":"ontoaxis","enabled":true,"groups":["/engineering"]},
			    {"username":"service-account-person","enabled":true,"groups":["/engineering"]},
			    {"username":"inactive","enabled":false,"groups":["/engineering"]},
			    {"username":"developer","enabled":true,"groups":["/engineering/backend"]},
			    {"username":"service-account-directory","serviceAccountClientId":"directory","enabled":true,
			     "clientRoles":{"realm-management":["view-users","view-clients"]}},
			    {"username":"service-account-sync","serviceAccountClientId":"sync","enabled":true,"groups":["/engineering"]}
			  ]
			}
			"""
		.formatted(DIRECTORY_SECRET, MACHINE_SECRET);

	@Container
	static final GenericContainer<?> keycloak = new GenericContainer<>(DockerImageName
		.parse("quay.io/keycloak/keycloak@sha256:7e66a96e4739239070aeaf72e4c5decf0f7f682cfc725b9f7ea2b336eaba38b3"))
		.withCopyToContainer(Transferable.of(REALM), "/opt/keycloak/data/import/isolated-realm.json")
		.withExposedPorts(8080)
		.withCommand("start-dev", "--import-realm")
		.waitingFor(Wait.forHttp("/realms/isolated/.well-known/openid-configuration")
			.withStartupTimeout(Duration.ofMinutes(2)));

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"))
		.withPassword(UUID.randomUUID().toString());

	@Autowired
	private WebApplicationContext context;

	/**
	 * 只使用测试容器的动态端口及本次生成的密钥。
	 * @param registry Spring 测试属性
	 */
	@DynamicPropertySource
	static void configure(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", postgres::getJdbcUrl);
		registry.add("spring.datasource.username", postgres::getUsername);
		registry.add("spring.datasource.password", postgres::getPassword);
		String prefix = "spring.security.oauth2.client.";
		registry.add(prefix + "provider.keycloak.issuer-uri", KeycloakCredentialIT::issuer);
		String web = prefix + "registration.keycloak.";
		registry.add(web + "provider", () -> "keycloak");
		registry.add(web + "client-id", () -> "web");
		registry.add(web + "client-secret", () -> WEB_SECRET);
		registry.add(web + "authorization-grant-type", () -> "authorization_code");
		registry.add(web + "scope", () -> "openid,profile");
		registry.add(web + "redirect-uri", () -> "http://localhost/login/oauth2/code/keycloak");
		String reader = prefix + "registration.keycloak-directory.";
		registry.add(reader + "provider", () -> "keycloak");
		registry.add(reader + "client-id", () -> "directory");
		registry.add(reader + "client-secret", () -> DIRECTORY_SECRET);
		registry.add(reader + "authorization-grant-type", () -> "client_credentials");
	}

	/**
	 * @return 测试域的实际签发地址
	 */
	private static String issuer() {
		return "http://" + keycloak.getHost() + ":" + keycloak.getMappedPort(8080) + "/realms/isolated";
	}

	/**
	 * 两个容器与宿主机时钟可能存在偏差。仅在签发时间仍早于登记时间时重新取值。
	 * @param validAfter 机器应用登记时间
	 * @return 在登记生效后签发且已到签发时间的真实令牌
	 * @throws Exception 解析失败或等待中断
	 */
	private String machineToken(Instant validAfter) throws Exception {
		var client = ClientRegistration.withRegistrationId("sync")
			.clientId("sync")
			.clientSecret(MACHINE_SECRET)
			.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
			.tokenUri(issuer() + "/protocol/openid-connect/token")
			.build();
		var tokenClient = new RestClientClientCredentialsTokenResponseClient();
		var grant = new OAuth2ClientCredentialsGrantRequest(client);
		for (int attempt = 0; attempt < 6; attempt++) {
			String token = tokenClient.getTokenResponse(grant).getAccessToken().getTokenValue();
			var issued = com.nimbusds.jwt.SignedJWT.parse(token).getJWTClaimsSet().getIssueTime().toInstant();
			if (!issued.isBefore(validAfter)) {
				assertThat(issued).isBefore(Instant.now().plusSeconds(5));
				Thread.sleep(Duration.between(Instant.now(), issued.plusMillis(25)));
				return token;
			}
			Thread.sleep(Duration.ofSeconds(1));
		}
		throw new AssertionError("Keycloak 签发时间持续早于应用登记时间，请检查容器时钟");
	}

	/**
	 * 在真实目录中区分直属成员和下级成员，排除停用身份与服务账号。
	 */
	@Test
	void readsDirectMembersForCreatorScope() {
		var directory = this.context.getBean(IdentityPlatformDirectory.class);
		String owner = directory.findUsers("ontoaxis", 1, 10).items().getFirst().id();
		String person = directory.findUsers("service-account-person", 1, 10).items().getFirst().id();
		String developer = directory.findUsers("developer", 1, 10).items().getFirst().id();
		assertThat(directory.getUser(person).enabled()).isTrue();
		var direct = directory.findUserDepartmentIds(owner);
		assertThat(direct).hasSize(1);
		assertThat(directory.findDepartmentMemberIds(direct.iterator().next()))
			.doesNotContain(directory.getServiceAccountSubject("sync"), developer, person)
			.containsExactly(owner);
		var descendants = directory.findDepartmentAndDescendantIds(direct);
		assertThat(descendants).hasSize(2);
		assertThat(descendants.stream().flatMap(id -> directory.findDepartmentMemberIds(id).stream()))
			.containsExactlyInAnyOrder(owner, developer);
	}

	/**
	 * 浏览器管理员使用测试 OIDC 会话，外部请求必须通过真实目录和签名验证。
	 * @throws Exception 接口调用或令牌解析失败
	 */
	@Test
	void acceptsOnlyCurrentMachineAndPersonalTokens() throws Exception {
		var directory = this.context.getBean(IdentityPlatformDirectory.class);
		String owner = directory.findUsers("ontoaxis", 1, 10).items().getFirst().id();
		var actor = new AuthenticatedIdentity(issuer(), owner, "ontoaxis");
		this.context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
		this.context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
		var role = this.context.getBean(RoleManagementService.class)
			.createRole("sync_reader", "同步读者", true, BusinessWriteFixtures.metadata());
		this.context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(),
					List.of("system:operation-type:read", "object:type:read", "object:instance:read"),
					BusinessWriteFixtures.metadata());
		var mvc = MockMvcBuilders.webAppContextSetup(this.context).apply(springSecurity()).build();
		var admin = oidcLogin().idToken(token -> token.issuer(issuer())
			.subject(owner)
			.issuedAt(Instant.now())
			.claim("preferred_username", "ontoaxis"));
		String path = "/api/integration/operation-type/options";
		String base = "/api/access/machine-application/";
		mvc.perform(post(base + "create").with(admin)
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(
					"""
							{"name":"同步","clientId":"sync","ownerSubject":"%s","purpose":"读取选项","roleId":"%s","scopes":["system:operation-type:read","object:type:read","object:instance:read"]}
							"""
						.formatted(owner, role.id())))
			.andExpect(status().isOk());
		var app = this.context.getBean(CredentialService.class).findMachine(issuer(), "sync");
		assertThat(app.subject()).isNotEqualTo(owner);
		var response = mvc
			.perform(post("/api/access/personal-token/create").with(admin)
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"个人脚本","scopes":["system:operation-type:read"]}
						"""))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse();
		String personal = JsonMapper.builder()
			.build()
			.readTree(response.getContentAsByteArray())
			.at("/data/token")
			.asString();
		mvc.perform(get(path).header("Authorization", "Bearer " + personal)).andExpect(status().isOk());
		String bearer = "Bearer " + machineToken(app.validAfter().toInstant());
		mvc.perform(get(path).header("Authorization", bearer)).andExpect(status().isOk());
		mvc.perform(get("/api/integration/dictionary/unknown/options").header("Authorization", bearer))
			.andExpect(status().isForbidden());
		assertThat(mcpTools(mvc, bearer).size()).isZero();
		mvc.perform(post(base + app.id() + "/mcp/save").with(admin)
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"version":0,"tools":["list_object_types"],"resources":["OBJECT:%s"]}
					""".formatted(UUID.randomUUID()))).andExpect(status().isOk());
		var tools = mcpTools(mvc, bearer);
		assertThat(tools.size()).isOne();
		assertThat(tools.get(0).path("name").asString()).isEqualTo("list_object_types");
		assertThat(mcpTools(mvc, "Bearer " + personal).size()).isZero();
		mvc.perform(post(base + app.id() + "/invalidate").with(admin)
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"version\":1}")).andExpect(status().isOk());
		mvc.perform(get(path).header("Authorization", bearer)).andExpect(status().isUnauthorized());
		mvc.perform(get(path).header("Authorization", "Bearer " + personal)).andExpect(status().isOk());
	}

	/** 使用真实签名的令牌通过 WebMVC、Spring Security 与 SDK 过滤目录。 */
	private tools.jackson.databind.JsonNode mcpTools(org.springframework.test.web.servlet.MockMvc mvc, String bearer)
			throws Exception {
		var result = mvc
			.perform(post("/mcp").header("Authorization", bearer)
				.accept("application/json", "text/event-stream")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}
						"""))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse();
		var tools = JsonMapper.builder().build().readTree(result.getContentAsByteArray()).at("/result/tools");
		assertThat(tools.isArray()).isTrue();
		return tools;
	}

}
