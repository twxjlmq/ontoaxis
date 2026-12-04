package io.ontoaxis.app;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.access.config.AccessConfiguration;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.IdentityInitializationService;
import io.ontoaxis.system.config.SystemInitializationConfiguration;
import org.flywaydb.core.Flyway;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jooq.autoconfigure.JooqAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.ontoaxis.access.config.AccessManagementConfiguration;
import io.ontoaxis.access.service.AccessManagementService;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.ModuleCapabilityProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import io.ontoaxis.platform.capability.PermissionDefinition;

/**
 * 在隔离 PostgreSQL 上验证角色管理安全、版本冲突及事务审计回滚。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@Testcontainers
class AccessManagementTest {

	private static final String ISSUER = "https://idp.invalid/realms/test";

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"))
		.withDatabaseName("access_management_test")
		.withUsername("access_test")
		.withPassword(UUID.randomUUID().toString());

	/**
	 * 每项测试重新创建容器内隔离模式。
	 */
	@BeforeEach
	void reset() {
		SecurityContextHolder.clearContext();
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.cleanDisabled(false)
			.load()
			.clean();
	}

	/**
	 * 验证未认证、内置角色保护、版本及事务回滚。
	 */
	@Test
	void protectsManagementAndRollsBackAuditFailure() {
		withContext(context -> {
			var management = context.getBean(AccessManagementService.class);
			var database = context.getBean(DSLContext.class);
			assertThatThrownBy(() -> management.create("reader", "读取者", true))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			management.synchronizeCapabilities();
			management.observe(new AuthenticatedIdentity(ISSUER, "member", "成员"));
			var role = management.create("reader", "读取者", true);
			assertThat(role.version()).isZero();
			assertThatThrownBy(() -> management.update("system_admin", "管理员", false, 0))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			role = management.savePermissions("reader", List.of(AccessManagementService.MANAGE), role.version());
			assertThat(role.version()).isEqualTo(1);
			assertThatThrownBy(() -> management.update("reader", "旧请求", true, 0))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			role = management.member("reader", ISSUER, "member", role.version(), true);
			login("member");
			assertThat(management.currentPermissions()).contains(AccessManagementService.MANAGE);
			long delegatedVersion = role.version();
			assertThatThrownBy(
					() -> management.savePermissions("reader", List.of("test:secret:manage"), delegatedVersion))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			assertThatThrownBy(() -> management.member("system_admin", ISSUER, "member", 0, true))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			login("admin");
			role = management.member("reader", ISSUER, "member", role.version(), false);
			login("member");
			assertThat(management.currentPermissions()).isEmpty();
			assertThatThrownBy(() -> management.roles("", 1, 20))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			login("admin");
			assertThatThrownBy(() -> management.member("system_admin", ISSUER, "admin", 0, false))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			database.execute(
					"alter table public.access_management_audit add constraint reject_test_audit check (operation <> 'ROLE_UPDATED')");
			long version = role.version();
			assertThatThrownBy(() -> management.update("reader", "不能提交", false, version))
				.isInstanceOf(RuntimeException.class);
			assertThat(management.roles("reader", 1, 20).items().getFirst().name()).isEqualTo("读取者");
			assertThat(database.fetchOne(
					"select permission_codes from public.access_management_audit where operation='ROLE_PERMISSIONS_UPDATED'")
				.get(0, String.class)).contains(AccessManagementService.MANAGE);
			SecurityContextHolder.clearContext();
		});
	}

	/**
	 * 两个连接同时撤销管理员时只能提交一次并保留最后一人。
	 */
	@Test
	void serializesConcurrentAdministratorRevocation() {
		withContext(context -> {
			var management = context.getBean(AccessManagementService.class);
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			management.synchronizeCapabilities();
			management.observe(new AuthenticatedIdentity(ISSUER, "second", "第二管理员"));
			var role = management.member("system_admin", ISSUER, "second", 0, true);
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				var tasks = List.of("admin", "second").stream().map(subject -> CompletableFuture.supplyAsync(() -> {
					login("admin");
					try {
						start.await();
						management.member("system_admin", ISSUER, subject, role.version(), false);
						return true;
					}
					catch (io.ontoaxis.platform.web.BusinessException exception) {
						return false;
					}
					catch (InterruptedException exception) {
						Thread.currentThread().interrupt();
						throw new IllegalStateException(exception);
					}
					finally {
						SecurityContextHolder.clearContext();
					}
				}, executor)).toList();
				start.countDown();
				assertThat(tasks.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count())
					.isEqualTo(1);
			}
			assertThat(context.getBean(DSLContext.class)
				.fetchOne("select count(*) from public.access_subject_role where role_code='system_admin'")
				.get(0, Long.class)).isEqualTo(1);
			SecurityContextHolder.clearContext();
		});
	}

	/**
	 * 建立仅测试使用的已验证 OIDC 上下文。
	 * @param subject 稳定主体
	 */
	private void login(String subject) {
		var token = new OidcIdToken("test", Instant.now(), Instant.now().plusSeconds(300),
				Map.of("iss", ISSUER, "sub", subject));
		var user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), token);
		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(user, "", user.getAuthorities()));
	}

	/**
	 * 装配真实数据源及业务配置。
	 * @param assertions 用例断言
	 */
	private void withContext(Consumer<AssertableApplicationContext> assertions) {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
					DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class,
					JooqAutoConfiguration.class, FlywayAutoConfiguration.class))
			.withUserConfiguration(TestConfiguration.class)
			.withPropertyValues("spring.datasource.url=" + postgres.getJdbcUrl(),
					"spring.datasource.username=" + postgres.getUsername(),
					"spring.datasource.password=" + postgres.getPassword(),
					"ontoaxis.system.initialization.enabled=true",
					"ontoaxis.system.initialization.admin-username=ontoaxis")
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertions.accept(context);
			});
	}

	/**
	 * 提供测试能力目录和可信身份源。
	 *
	 * @author 乌草坡
	 * @since 0.1.0-SNAPSHOT
	 */
	@Configuration(proxyBeanMethods = false)
	@Import({ AccessConfiguration.class, AccessManagementConfiguration.class, SystemInitializationConfiguration.class })
	static class TestConfiguration {

		/**
		 * 提供被委派者不持有的额外注册权限以验证防提权。
		 * @return 测试模块声明
		 */
		@Bean
		ModuleCapabilityProvider testCapabilities() {
			return new ModuleCapabilityProvider() {
				@Override
				public List<PermissionDefinition> permissions() {
					return List.of(new PermissionDefinition("test:secret:manage", "受限测试权限", "test"));
				}

				@Override
				public List<io.ontoaxis.platform.capability.NavigationEntry> entries() {
					return List.of();
				}
			};
		}

		/**
		 * 汇总测试模块能力。
		 * @param providers 模块声明
		 * @return 能力目录
		 */
		@Bean
		CapabilityRegistry capabilityRegistry(List<ModuleCapabilityProvider> providers) {
			return new CapabilityRegistry(providers);
		}

		/**
		 * 创建不访问网络的可信注册仓库。
		 * @return OIDC注册信息
		 */
		@Bean
		ClientRegistrationRepository clientRegistrationRepository() {
			return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("keycloak")
				.clientId("test")
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("http://localhost/callback")
				.scope("openid", "profile")
				.authorizationUri("https://idp.invalid/auth")
				.tokenUri("https://idp.invalid/token")
				.jwkSetUri("https://idp.invalid/certs")
				.issuerUri(ISSUER)
				.build());
		}

	}

}
