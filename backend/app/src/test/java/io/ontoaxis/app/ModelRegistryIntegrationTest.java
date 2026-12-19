package io.ontoaxis.app;

import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import io.ontoaxis.llm.config.ModelConfiguration;
import io.ontoaxis.llm.dto.SaveLlmProviderDTO;
import io.ontoaxis.llm.repository.impl.ModelProviderStore;
import io.ontoaxis.llm.service.impl.ModelRegistry;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.CredentialCipher;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 在隔离数据库验证新增菜单、操作权限、注册版本和停用删除。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ModelRegistryIntegrationTest {

	@Test
	void initializesAndManagesProviders() throws Exception {
		String port = System.getenv("ONTOAXIS_TEST_LLM_PORT");
		if (port != null) {
			verify("jdbc:postgresql://127.0.0.1:" + Integer.parseInt(port) + "/llm_test", "llm_fixture",
					System.getenv("ONTOAXIS_TEST_LLM_PASSWORD"));
			return;
		}
		try (var db = new PostgreSQLContainer(DockerImageName
			.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
			.asCompatibleSubstituteFor("postgres"))) {
			db.start();
			verify(db.getJdbcUrl(), db.getUsername(), db.getPassword());
		}
	}

	private void verify(String url, String user, String password) throws Exception {
		var flyway = Flyway.configure().dataSource(url, user, password).load();
		flyway.migrate();
		assertThat(flyway.migrate().migrationsExecuted).isZero();
		try (var db = DriverManager.getConnection(url, user, password);
				var statement = db.createStatement();
				var rows = statement.executeQuery("""
						SELECT o.permission_code FROM sys_menu_route r JOIN sys_menu_operation o ON r.menu_id=o.menu_id
						WHERE r.route_path='/system/llm-providers'
						""")) {
			var operations = new ArrayList<String>();
			while (rows.next())
				operations.add(rows.getString(1));
			assertThat(operations).containsExactlyInAnyOrder("system:llm-provider:create", "system:llm-provider:update",
					"system:llm-provider:delete", "system:llm-provider:execute");
		}
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
					HibernateJpaAutoConfiguration.class, TransactionAutoConfiguration.class))
			.withUserConfiguration(ModelConfiguration.class, ModelRegistry.class, ModelProviderStore.class,
					ResourceAuditService.class)
			.withPropertyValues("spring.datasource.url=" + url, "spring.datasource.username=" + user,
					"spring.datasource.password=" + password, "spring.jpa.hibernate.ddl-auto=validate",
					"ontoaxis.aip.credential-key=" + Base64.getEncoder().encodeToString(new byte[32]),
					"ontoaxis.aip.presets.example.name=示例",
					"ontoaxis.aip.presets.example.endpoint=https://api.example.com/v1")
			.run(context -> {
				assertThat(context).hasNotFailed();
				var registry = context.getBean(ModelRegistry.class);
				var admin = new AuthenticatedIdentity("issuer", "user", "admin");
				var models = List.of("demo", "demo:2");
				assertThat(registry.list()).isEmpty();
				var local = registry.save(admin, null,
						new SaveLlmProviderDTO("本地", null, "http://localhost:11434", null, false, models, false, 0));
				assertThat(local.preset()).isNull();
				assertThat(local.keyConfigured()).isFalse();
				var connection = registry.loadProviderVersion(local.id(), local.version()).connection();
				assertThat(connection.endpoint().toASCIIString())
					.isEqualTo("http://127.0.0.1:11434/v1/chat/completions");
				assertThat(connection.apiKey()).isNull();
				registry.remove(admin, local.id(), local.version());
				var endpoint = "https://api.example.com/v1/chat/completions";
				var saved = registry.save(admin, null,
						new SaveLlmProviderDTO("示例", "example", endpoint, "api-fixture", false, models, true, 0));
				assertThat(saved.keyConfigured()).isTrue();
				assertThat(saved.toString()).doesNotContain("api-fixture");
				try (var db = DriverManager.getConnection(url, user, password);
						var statement = db.createStatement();
						var rows = statement.executeQuery("SELECT encrypted_api_key FROM ont_llm_provider")) {
					assertThat(rows.next()).isTrue();
					String encrypted = rows.getString(1);
					assertThat(encrypted).isNotBlank().doesNotContain("api-fixture");
					var cipher = context.getBean(CredentialCipher.class);
					assertThatThrownBy(() -> cipher.decrypt("different", "llm", endpoint, encrypted))
						.isInstanceOf(BusinessException.class);
					assertThatThrownBy(() -> cipher.decrypt(saved.id(), "llm", "other", encrypted))
						.isInstanceOf(BusinessException.class);
				}
				assertThat(registry.lookup(saved.id(), saved.version(), endpoint, "", false).apiKey())
					.isEqualTo("api-fixture");
				assertThatThrownBy(
						() -> registry.lookup(saved.id(), saved.version(), "https://other.example.com/v1", "", false))
					.isInstanceOf(BusinessException.class);
				assertThatThrownBy(() -> registry.save(admin, saved.id(), new SaveLlmProviderDTO("本地", null,
						"https://other.example.com/v1", null, false, models, true, saved.version())))
					.isInstanceOf(BusinessException.class);
				assertThat(registry.list()).singleElement().satisfies(row -> {
					assertThat(row.id()).isEqualTo(saved.id());
					assertThat(row.preset()).isEqualTo("example");
					assertThat(row.endpoint()).isEqualTo(endpoint);
					assertThat(row.models()).isEqualTo(models);
				});
				assertThatThrownBy(() -> registry.remove(admin, saved.id(), saved.version()))
					.isInstanceOf(BusinessException.class)
					.hasMessageContaining("停用");
				var editor = new AuthenticatedIdentity("issuer", "editor", "tester");
				var disabled = registry.save(editor, saved.id(),
						new SaveLlmProviderDTO("示例", "example", endpoint, null, false, models, false, saved.version()));
				assertThat(registry.loadProviderVersion(saved.id(), disabled.version()).connection().apiKey())
					.isEqualTo("api-fixture");
				assertThat(disabled.audit().creatorId()).isEqualTo(admin.subject());
				assertThat(disabled.audit().updaterId()).isEqualTo(editor.subject());
				assertThat(disabled.version()).isGreaterThan(saved.version());
				assertThatThrownBy(() -> registry.loadProviderVersion(saved.id(), saved.version()))
					.isInstanceOf(BusinessException.class)
					.hasMessageContaining("变更");
				var rotated = registry.save(admin, saved.id(), new SaveLlmProviderDTO("示例", null, endpoint, "new-key",
						false, models, false, disabled.version()));
				assertThat(registry.loadProviderVersion(saved.id(), rotated.version()).connection().apiKey())
					.isEqualTo("new-key");
				var cleared = registry.save(admin, saved.id(), new SaveLlmProviderDTO("本地", null,
						"http://localhost:11434", null, true, models, false, rotated.version()));
				assertThat(cleared.keyConfigured()).isFalse();
				assertThat(registry.loadProviderVersion(saved.id(), cleared.version()).connection().apiKey()).isNull();
				registry.remove(admin, cleared.id(), cleared.version());
				assertThat(registry.list()).isEmpty();
			});
	}

}
