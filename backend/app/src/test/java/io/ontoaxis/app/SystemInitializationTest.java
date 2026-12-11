package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import io.ontoaxis.access.IdentityAdmissionProperties;
import io.ontoaxis.access.service.impl.DefaultIdentityAdmissionService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityInitializationService;
import io.ontoaxis.basic.config.BasicConfiguration;
import io.ontoaxis.basic.config.SystemInitializationConfiguration;
import io.ontoaxis.basic.service.AdministratorService;
import io.ontoaxis.basic.service.RoleService;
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
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jooq.autoconfigure.JooqAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.PersistenceExceptionTranslationAutoConfiguration;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 在隔离 PostgreSQL 18 上验证首次初始化、并发竞争、跨模块回滚和重启后的稳定授权。
 *
 * <p>
 * 仅连接 Testcontainers 新建的测试数据库，不使用本地部署密码；不以 H2 替代行锁和事务行为。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class SystemInitializationTest {

	private static final String ISSUER = "https://idp.invalid/realms/test";

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"))
		.withDatabaseName("ontoaxis_initialization_test")
		.withUsername("initialization_test")
		.withPassword(UUID.randomUUID().toString());

	/** 每项测试只清理此临时容器中的测试 schema。 */
	@BeforeEach
	void resetTestSchemas() {
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.schemas("public")
			.cleanDisabled(false)
			.load()
			.clean();
	}

	/** 只接受可信 issuer 下与配置完全一致的 preferred_username。 */
	@Test
	void initializesOnlyConfiguredVerifiedIdentity() {
		withContext("ontoaxis", context -> {
			var initializer = context.getBean(IdentityInitializationService.class);
			var administrators = context.getBean(AdministratorService.class);
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "other", "other"));
			initializer.initializeIfEligible(new AuthenticatedIdentity("https://other.invalid", "foreign", "ontoaxis"));
			assertThat(initialized(context)).isFalse();
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "first-sub", "ontoaxis"));
			assertThat(initialized(context)).isTrue();
			assertThat(administrators.isAdministrator(ISSUER, "first-sub")).isTrue();
			assertThat(countInitialRoleAudit(context)).isEqualTo(1);
			var admission = new DefaultIdentityAdmissionService(new IdentityAdmissionProperties(Set.of()),
					context.getBean(ClientRegistrationRepository.class), context.getBean(RoleService.class));
			assertThat(admission.isAdmitted(ISSUER, "first-sub")).isTrue();
			assertThat(admission.isAdmitted(ISSUER, "other")).isFalse();
		});
	}

	/** 完成标记持久化，重启和修改用户名配置不能授权第二个身份。 */
	@Test
	void persistsCompletionAcrossContextRestartAndConfigurationChange() {
		withContext("ontoaxis", context -> context.getBean(IdentityInitializationService.class)
			.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "first-sub", "ontoaxis")));
		withContext("replacement", context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "second-sub", "replacement"));
			assertThat(context.getBean(AdministratorService.class).isAdministrator(ISSUER, "first-sub")).isTrue();
			assertThat(context.getBean(AdministratorService.class).isAdministrator(ISSUER, "second-sub")).isFalse();
			assertThat(count(context, "sys_subject_role")).isEqualTo(1);
		});
	}

	/** 撤销授权及同名账户重建均不能重新触发初始化。 */
	@Test
	void doesNotReinitializeAfterGrantRemovalOrUsernameReuse() {
		withContext("ontoaxis", context -> {
			var initializer = context.getBean(IdentityInitializationService.class);
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "original", "ontoaxis"));
			context.getBean(DSLContext.class).execute("delete from sys_subject_role");
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "original", "ontoaxis"));
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "recreated", "ontoaxis"));
			assertThat(initialized(context)).isTrue();
			assertThat(count(context, "sys_subject_role")).isZero();
			assertThat(countInitialRoleAudit(context)).isEqualTo(1);
		});
	}

	/** 审计失败时授权和状态正常提交，重复初始化不重新授权或补造成功审计。 */
	@Test
	void initializesDespiteAuditFailureWithoutRegranting() {
		withContext("ontoaxis", context -> {
			var dslContext = context.getBean(DSLContext.class);
			var initializer = context.getBean(IdentityInitializationService.class);
			dslContext.execute(
					"alter table sys_change_audit_log add constraint reject_initial_audit check (operation <> 'ROLE_ASSIGNED')");
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "first", "ontoaxis"));
			assertThat(initialized(context)).isTrue();
			assertThat(count(context, "sys_subject_role")).isEqualTo(1);
			assertThat(countInitialRoleAudit(context)).isZero();
			dslContext.execute("alter table sys_change_audit_log drop constraint reject_initial_audit");
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "first", "ontoaxis"));
			assertThat(initialized(context)).isTrue();
			assertThat(count(context, "sys_subject_role")).isEqualTo(1);
		});
	}

	/** 初始化业务写入失败仍回滚角色关联和状态，不能发出成功审计。 */
	@Test
	void businessFailureRollsBackInitializationWithoutSuccessNotification() {
		withContext("ontoaxis", context -> {
			var database = context.getBean(DSLContext.class);
			database.execute(
					"alter table sys_initialization_state add constraint reject_initial_business check (not initialized)");
			assertThatThrownBy(() -> context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "first", "ontoaxis")))
				.isInstanceOf(RuntimeException.class);
			assertThat(initialized(context)).isFalse();
			assertThat(count(context, "sys_subject_role")).isZero();
			assertThat(countInitialRoleAudit(context)).isZero();
		});
	}

	/** 固定状态行丢失属于数据异常，不能当作全新系统补种。 */
	@Test
	void refusesMissingInitializationMarker() {
		withContext("ontoaxis", context -> {
			context.getBean(DSLContext.class).execute("delete from sys_initialization_state");
			assertThatThrownBy(() -> context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "first", "ontoaxis")))
				.isInstanceOf(IllegalStateException.class);
			assertThat(count(context, "sys_initialization_state")).isZero();
			assertThat(count(context, "sys_subject_role")).isZero();
		});
	}

	/** 多个连接同时登录只能提交一个管理员和一条成功审计。 */
	@Test
	void serializesConcurrentInitializationAcrossConnections() {
		withContext("ontoaxis", context -> {
			var initializer = context.getBean(IdentityInitializationService.class);
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(8)) {
				CompletableFuture<?>[] tasks = new CompletableFuture<?>[8];
				for (int i = 0; i < tasks.length; i++) {
					String subject = "candidate-" + i;
					tasks[i] = CompletableFuture.runAsync(() -> {
						try {
							start.await();
							initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, subject, "ontoaxis"));
						}
						catch (InterruptedException exception) {
							Thread.currentThread().interrupt();
							throw new IllegalStateException(exception);
						}
					}, executor);
				}
				start.countDown();
				CompletableFuture.allOf(tasks).join();
			}
			assertThat(initialized(context)).isTrue();
			assertThat(count(context, "sys_subject_role")).isEqualTo(1);
			assertThat(countInitialRoleAudit(context)).isEqualTo(1);
		});
	}

	/** 关闭用户名引导后仍能使用已有的稳定身份授权。 */
	@Test
	void keepsAdministratorGrantWhenBootstrapIsDisabled() {
		withContext("ontoaxis", context -> context.getBean(IdentityInitializationService.class)
			.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "first", "ontoaxis")));
		withContext("", false, context -> {
			assertThat(context).doesNotHaveBean(IdentityInitializationService.class);
			assertThat(context.getBean(AdministratorService.class).isAdministrator(ISSUER, "first")).isTrue();
			assertThat(initialized(context)).isTrue();
		});
	}

	/** 数据结构不可查询时失败关闭，不建立授权或重建状态。 */
	@Test
	void refusesDatabaseStateReadFailure() {
		withContext("ontoaxis", context -> {
			context.getBean(DSLContext.class)
				.execute("alter table sys_initialization_state rename to unavailable_state");
			assertThatThrownBy(() -> context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "first", "ontoaxis")))
				.isInstanceOf(RuntimeException.class);
			assertThat(count(context, "sys_subject_role")).isZero();
			assertThat(count(context, "public.unavailable_state")).isEqualTo(1);
		});
	}

	/** 全新建库只使用 public，模块归属通过表名前缀区分。 */
	@Test
	void usesPublicSchemaWithoutModuleSchemas() {
		withContext("ontoaxis", context -> {
			Integer schemas = context.getBean(DSLContext.class)
				.fetchOne(
						"select count(*) from information_schema.schemata where schema_name in ('ont_access', 'ont_system')")
				.get(0, Integer.class);
			assertThat(schemas).isZero();
			assertThat(count(context, "sys_initialization_state")).isEqualTo(1);
		});
	}

	/** 普通角色与管理员共用角色关系，功能权限由明确关联决定。 */
	@Test
	void ordinaryRoleUsesSharedAssignmentsAndPermissions() {
		withContext("ontoaxis", context -> {
			var dslContext = context.getBean(DSLContext.class);
			var roles = context.getBean(RoleService.class);
			dslContext.execute("insert into sys_role(code,name) values ('data_reader','数据读取者')");
			dslContext.execute("insert into sys_permission(code,name) values ('dataset:read','读取数据集')");
			dslContext.execute(
					"insert into sys_role_permission(role_id,permission_id) select r.id,p.id from sys_role r cross join sys_permission p where r.code='data_reader' and p.code='dataset:read'");
			var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
			transaction.executeWithoutResult(status -> roles.assignRole(ISSUER, "reader", "data_reader"));
			transaction.executeWithoutResult(status -> roles.assignRole(ISSUER, "reader", "data_reader"));
			assertThat(roles.hasRole(ISSUER, "reader", "data_reader")).isTrue();
			assertThat(roles.hasPermission(ISSUER, "reader", "dataset:read")).isTrue();
			assertThat(roles.hasPermission(ISSUER, "reader", "system:role:authorize")).isFalse();
			assertThat(context.getBean(AdministratorService.class).isAdministrator(ISSUER, "reader")).isFalse();
			var admission = new DefaultIdentityAdmissionService(new IdentityAdmissionProperties(Set.of()),
					context.getBean(ClientRegistrationRepository.class), roles);
			assertThat(admission.isAdmitted(ISSUER, "reader")).isTrue();
			assertThat(count(context, "sys_subject_role")).isEqualTo(1);
			assertThat(countInitialRoleAudit(context)).isEqualTo(1);
			dslContext.execute("update sys_permission set enabled=false where code='dataset:read'");
			assertThat(roles.hasPermission(ISSUER, "reader", "dataset:read")).isFalse();
			dslContext.execute("update sys_permission set enabled=true where code='dataset:read'");
			dslContext.execute("update sys_role set enabled=false where code='data_reader'");
			assertThat(roles.hasRole(ISSUER, "reader", "data_reader")).isFalse();
			assertThat(roles.hasPermission(ISSUER, "reader", "dataset:read")).isFalse();
			assertThat(admission.isAdmitted(ISSUER, "reader")).isFalse();
			assertThatThrownBy(
					() -> transaction.executeWithoutResult(status -> roles.assignRole(ISSUER, "other", "data_reader")))
				.isInstanceOf(IllegalArgumentException.class);
		});
	}

	/** 系统管理员只获得明确配置的权限，不隐式绕过任意权限检查。 */
	@Test
	void administratorUsesBuiltinRoleAndExplicitPermissions() {
		withContext("ontoaxis", context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			var roles = context.getBean(RoleService.class);
			assertThat(roles.hasRole(ISSUER, "admin", "system_admin")).isTrue();
			// 此上下文只测试初始化，显式模拟模块目录同步后授予的功能权限。
			var database = context.getBean(DSLContext.class);
			database.execute(
					"insert into sys_permission(code,name) values ('system:role:authorize','配置角色授权') on conflict (code) do nothing");
			database.execute(
					"insert into sys_role_permission(role_id,permission_id) select r.id,p.id from sys_role r cross join sys_permission p where r.code='system_admin' and p.code='system:role:authorize' on conflict do nothing");
			assertThat(roles.hasPermission(ISSUER, "admin", "system:role:authorize")).isTrue();
			assertThat(roles.hasPermission(ISSUER, "admin", "undeclared:permission")).isFalse();
			assertThat(roles.hasRole("https://other.invalid", "admin", "system_admin")).isFalse();
			roles.assignRole(ISSUER, "other", "system_admin");
			assertThat(roles.hasRole(ISSUER, "other", "system_admin")).isTrue();
			database.execute(
					"alter table sys_change_audit_log add constraint reject_standalone_grant check(actor_subject <> 'standalone-failed')");
			roles.assignRole(ISSUER, "standalone-failed", "system_admin");
			assertThat(roles.hasAnyRole(ISSUER, "standalone-failed")).isTrue();
		});
	}

	/** 建表描述须实际写入 PostgreSQL 元数据，不能只存在 SQL 文件中。 */
	@Test
	void persistsBusinessTableAndColumnDescriptions() {
		withContext("ontoaxis", context -> {
			var dslContext = context.getBean(DSLContext.class);
			var tables = dslContext.fetch(
					"select c.oid, c.relname as name, obj_description(c.oid, 'pg_class') as description from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relkind='r' and c.relname like 'sys_%'");
			assertThat(tables).extracting(table -> table.get("name", String.class))
				.contains("sys_role", "sys_permission", "sys_subject_role", "sys_role_permission",
						"sys_change_audit_log", "sys_initialization_state");
			for (var table : tables) {
				assertThat(table.get("description", String.class)).isNotBlank();
			}
			Integer missing = dslContext.fetchOne(
					"select count(*) from pg_attribute a join pg_class c on c.oid=a.attrelid join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relkind='r' and c.relname like 'sys_%' and a.attnum>0 and not a.attisdropped and nullif(col_description(c.oid,a.attnum),'') is null")
				.get(0, Integer.class);
			assertThat(missing).isZero();
		});
	}

	/**
	 * 使用真实 PostgreSQL 自动装配运行用例，关闭上下文后保留状态以验证重启。
	 * @param username 此次启动允许引导的管理员用户名
	 * @param assertions 用例断言
	 */
	private void withContext(String username, Consumer<AssertableApplicationContext> assertions) {
		withContext(username, true, assertions);
	}

	/**
	 * 装配可开启或关闭用户名引导的测试上下文。
	 * @param username 引导用户名
	 * @param enabled 是否启用首次初始化扩展
	 * @param assertions 用例断言
	 */
	private void withContext(String username, boolean enabled, Consumer<AssertableApplicationContext> assertions) {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
					HibernateJpaAutoConfiguration.class, PersistenceExceptionTranslationAutoConfiguration.class,
					DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class,
					JooqAutoConfiguration.class, FlywayAutoConfiguration.class))
			.withBean(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class,
					() -> org.mockito.Mockito.mock(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class))
			.withUserConfiguration(io.ontoaxis.web.config.CapabilityConfiguration.class, TestConfiguration.class)
			.withPropertyValues("spring.datasource.url=" + postgres.getJdbcUrl(),
					"spring.datasource.username=" + postgres.getUsername(),
					"spring.datasource.password=" + postgres.getPassword(),
					"ontoaxis.system.initialization.enabled=" + enabled,
					"ontoaxis.system.initialization.admin-username=" + username)
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertions.accept(context);
			});
	}

	/**
	 * 读取测试数据库中的完成标记。
	 * @param context 测试应用上下文
	 * @return 唯一状态行的完成标记
	 */
	private boolean initialized(AssertableApplicationContext context) {
		return context.getBean(DSLContext.class)
			.fetchOne("select initialized from sys_initialization_state where id='1'")
			.get(0, Boolean.class);
	}

	/**
	 * 统计测试固定表的行数，表名仅由测试代码常量提供。
	 * @param context 测试上下文
	 * @param table 固定测试表名
	 * @return 当前行数
	 */
	private int count(AssertableApplicationContext context, String table) {
		return context.getBean(DSLContext.class)
			.fetchCount(org.jooq.impl.DSL.table(org.jooq.impl.DSL.name(table.split("[.]"))));
	}

	/**
	 * 统计首次角色分配的审计，避免将其他管理事件误认为初始化事件。
	 * @param context 测试上下文
	 * @return 首次角色分配事件数
	 */
	private int countInitialRoleAudit(AssertableApplicationContext context) {
		return context.getBean(DSLContext.class)
			.fetchOne(
					"select count(*) from sys_change_audit_log where resource_type='ROLE' and operation='ROLE_ASSIGNED'")
			.get(0, Integer.class);
	}

	/**
	 * 装配真实模块配置和不访问外部身份平台的测试注册信息。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@Configuration(proxyBeanMethods = false)
	@Import({ BasicConfiguration.class, SystemInitializationConfiguration.class })
	static class TestConfiguration {

		/**
		 * 创建固定可信 issuer 的客户端注册仓库。
		 * @return 无网络发现的测试注册信息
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
				.providerConfigurationMetadata(Map.of())
				.build());
		}

	}

}
