package io.ontoaxis.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import io.ontoaxis.system.service.PermissionCatalogService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 从完整应用的真实 MVC 映射生成契约并检查快照，不连接真实身份平台或数据库。
 * <p>
 * 默认只比较；显式 -Dontoaxis.openapi.update=true 才允许更新源快照。此处不安装过滤器，安全链另由登录测试验证。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@SpringBootTest(classes = { OntoAxisApplication.class, OpenApiContractTest.IdentityConfiguration.class },
		properties = "spring.config.location=classpath:application-openapi-test.yaml")
class OpenApiContractTest {

	// 文档生成不执行数据库启动同步；实际同步由真实PG集成测试覆盖。
	@MockitoBean
	private PermissionCatalogService permissionCatalogService;

	@Autowired
	private WebApplicationContext applicationContext;

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	/**
	 * 真实 springdoc 输出必须与提交的快照一致，操作必须有唯一稳定名称。
	 * @throws Exception 文档请求或快照读取失败
	 */
	@Test
	void generatesAndVerifiesControllerContracts() throws Exception {
		var mvc = MockMvcBuilders.webAppContextSetup(this.applicationContext).build();
		Set<String> operationIds = new HashSet<>();
		Set<String> documentedMappings = new HashSet<>();
		for (String group : List.of("session", "management")) {
			String json = mvc.perform(get("/v3/api-docs/" + group))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString(StandardCharsets.UTF_8);
			JsonNode actual = this.jsonMapper.readTree(json);
			assertThat(actual.path("paths").size()).isPositive();
			actual.path("components")
				.path("schemas")
				.properties()
				.forEach(schema -> schema.getValue().path("properties").properties().forEach(field -> {
					String description = field.getValue().path("description").asString();
					assertThat(description).as("字段须有可读说明: %s.%s", schema.getKey(), field.getKey())
						.isNotBlank()
						.isNotEqualTo(field.getKey())
						.doesNotContain("{@link");
				}));

			actual.path("paths")
				.properties()
				.forEach(path -> path.getValue()
					.properties()
					.forEach(operation -> documentedMappings
						.add(operation.getKey().toUpperCase(Locale.ROOT) + " " + path.getKey())));
			for (JsonNode reference : actual.findValues("$ref")) {
				assertThat(reference.asString()).startsWith("#/components/");
				assertThat(actual.at(reference.asString().substring(1)).isMissingNode()).as("引用必须存在: %s", reference)
					.isFalse();
			}
			for (JsonNode path : actual.path("paths")) {
				for (JsonNode operation : path) {
					String id = operation.path("operationId").asString();
					assertThat(id).isNotBlank();
					assertThat(operationIds.add(id)).as("operationId 唯一: %s", id).isTrue();
					assertThat(operation.path("summary").asString()).isNotBlank();
				}
			}
			assertThat(json).doesNotContain("OidcUser", "HttpServletRequest", "WriteMetadataDTO", "CheckedEntryDTO");
			Path snapshot = Path.of("../../docs/contracts/" + group + ".openapi.json");
			if (Boolean.getBoolean("ontoaxis.openapi.update")) {
				Object canonical = canonical(this.jsonMapper.readValue(json, Object.class));
				Files.writeString(snapshot,
						this.jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(canonical) + "\n");
			}
			assertThat(actual).as("%s 契约变化，请运行显式更新命令", group)
				.isEqualTo(this.jsonMapper.readTree(Files.readString(snapshot)));
			if (group.equals("management")) {
				JsonNode schemas = actual.path("components").path("schemas");
				assertThat(schemas.path("PageDataRoleVO")
					.path("properties")
					.path("items")
					.path("items")
					.path("$ref")
					.asString()).isEqualTo("#/components/schemas/RoleVO");
				assertThat(schemas.path("MenuVO").path("properties").path("parentId").path("type").toString())
					.contains("null");
				assertThat(schemas.path("CreateRoleVO").path("properties").path("code").path("description").asString())
					.contains("自动生成");
				assertThat(schemas.path("CreateRoleVO").path("required").toString()).doesNotContain("code");
				assertThat(schemas.path("RoleVO").path("properties").path("name").path("description").asString())
					.isNotBlank();
				assertThat(actual.path("paths").path("/api/system/role/list").path("get").path("parameters").toString())
					.contains("pageSize")
					.doesNotContain("pageRequest");
			}
		}
		var mappings = this.applicationContext.getBean("requestMappingHandlerMapping",
				RequestMappingHandlerMapping.class);
		mappings.getHandlerMethods().forEach((mapping, handler) -> {
			if (!handler.getBeanType().getPackageName().startsWith("io.ontoaxis."))
				return;
			for (String path : mapping.getPatternValues()) {
				if (!path.startsWith("/api/"))
					continue;
				for (var method : mapping.getMethodsCondition().getMethods()) {
					assertThat(documentedMappings).as("实际API不能漏出契约: %s %s", method, path)
						.contains(method.name() + " " + path);
				}
			}
		});

	}

	/**
	 * 排序对象键但保留数组顺序，保证不同运行端口和操作系统下快照稳定。
	 * @param value JSON 值
	 * @return 规范化值
	 */
	private Object canonical(Object value) {
		if (value instanceof Map<?, ?> map) {
			Map<String, Object> sorted = new TreeMap<>();
			map.forEach((key, item) -> sorted.put(key.toString(), canonical(item)));
			return sorted;
		}
		if (value instanceof List<?> list) {
			return list.stream().map(this::canonical).toList();
		}
		return value;
	}

	/**
	 * 提供固定 OIDC 元数据，契约测试禁止网络发现。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@TestConfiguration(proxyBeanMethods = false)
	static class IdentityConfiguration {

		/**
		 * @return 仅用于文档装配的可信测试客户端
		 */
		@Bean
		ClientRegistrationRepository clientRegistrationRepository() {
			return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("keycloak")
				.clientId("contract-test")
				.clientSecret("unused-test-secret")
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("http://localhost/login/oauth2/code/keycloak")
				.scope("openid", "profile")
				.authorizationUri("https://idp.invalid/auth")
				.tokenUri("https://idp.invalid/token")
				.jwkSetUri("https://idp.invalid/certs")
				.issuerUri("https://idp.invalid/realms/test")
				.build());
		}

	}

}
