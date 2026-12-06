package io.ontoaxis.app;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.access.config.AccessConfiguration;
import io.ontoaxis.system.config.OperationAuditConfiguration;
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
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.access.service.RoleMemberService;
import io.ontoaxis.access.service.IdentityDirectoryService;
import io.ontoaxis.access.service.support.PermissionCatalogService;
import io.ontoaxis.access.service.AuthorizationService;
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
 * @since 0.1.0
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

	/** 拆分后的服务直接调用也必须鉴权，不能依赖旧门面或HTTP入口。 */
	@Test
	void rejectsUnauthenticatedCallsToEachManagementService() {
		withContext(context -> {
			SecurityContextHolder.clearContext();
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			String roleId = roleId(context, "system_admin");
			assertThatThrownBy(() -> roleManagementService.findRoles("", 1, 20)).isInstanceOfSatisfying(
					io.ontoaxis.platform.web.BusinessException.class,
					exception -> assertThat(exception.status()).isEqualTo(401));
			assertThatThrownBy(() -> roleManagementService.createRole("denied", "未认证", true)).isInstanceOfSatisfying(
					io.ontoaxis.platform.web.BusinessException.class,
					exception -> assertThat(exception.status()).isEqualTo(401));
			assertThatThrownBy(() -> rolePermissionService.findPermissions()).isInstanceOfSatisfying(
					io.ontoaxis.platform.web.BusinessException.class,
					exception -> assertThat(exception.status()).isEqualTo(401));
			assertThatThrownBy(() -> rolePermissionService.grantRolePermissions(roleId, List.of()))
				.isInstanceOfSatisfying(io.ontoaxis.platform.web.BusinessException.class,
						exception -> assertThat(exception.status()).isEqualTo(401));
			assertThatThrownBy(() -> roleMemberService.findRoleMembers(roleId)).isInstanceOfSatisfying(
					io.ontoaxis.platform.web.BusinessException.class,
					exception -> assertThat(exception.status()).isEqualTo(401));
			assertThatThrownBy(() -> roleMemberService.assignRoleMember(roleId, ISSUER, "unknown"))
				.isInstanceOfSatisfying(io.ontoaxis.platform.web.BusinessException.class,
						exception -> assertThat(exception.status()).isEqualTo(401));
			assertThatThrownBy(() -> roleMemberService.revokeRoleMember(roleId, ISSUER, "unknown"))
				.isInstanceOfSatisfying(io.ontoaxis.platform.web.BusinessException.class,
						exception -> assertThat(exception.status()).isEqualTo(401));
			assertThatThrownBy(() -> identityDirectoryService.findIdentities("", 1, 20)).isInstanceOfSatisfying(
					io.ontoaxis.platform.web.BusinessException.class,
					exception -> assertThat(exception.status()).isEqualTo(401));
			assertThat(context.getBean(DSLContext.class)
				.fetchOne("select count(*) from public.ont_operation_audit")
				.get(0, Integer.class)).isZero();
		});
	}

	/**
	 * 验证未认证、内置角色保护、版本及事务回滚。
	 */
	@Test
	void protectsManagementAndRollsBackAuditFailure() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			var permissionCatalogService = context.getBean(PermissionCatalogService.class);
			var authorizationService = context.getBean(AuthorizationService.class);
			var database = context.getBean(DSLContext.class);
			assertThatThrownBy(() -> roleManagementService.createRole("reader", "读取者", true))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			permissionCatalogService.synchronizeCapabilities();
			identityDirectoryService.observe(new AuthenticatedIdentity(ISSUER, "member", "成员"));
			var role = roleManagementService.createRole("reader", "读取者", true);
			assertThat(role.version()).isZero();
			assertThatThrownBy(() -> roleManagementService.updateRole(roleId(context, "system_admin"), "管理员", false, 0))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			role = rolePermissionService.replaceRolePermissions(roleId(context, "reader"),
					List.of(RoleManagementService.MANAGE_PERMISSION), role.version());
			assertThat(role.version()).isEqualTo(1);
			assertThatThrownBy(() -> roleManagementService.updateRole(roleId(context, "reader"), "旧请求", true, 0))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			role = roleMemberService.assignRoleMember(roleId(context, "reader"), ISSUER, "member");
			login("member");
			assertThat(authorizationService.currentPermissions()).contains(RoleManagementService.MANAGE_PERMISSION);
			long delegatedVersion = role.version();
			assertThatThrownBy(() -> rolePermissionService.replaceRolePermissions(roleId(context, "reader"),
					List.of("test:secret:manage"), delegatedVersion))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			assertThatThrownBy(
					() -> roleMemberService.assignRoleMember(roleId(context, "system_admin"), ISSUER, "member"))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			login("admin");
			role = roleMemberService.revokeRoleMember(roleId(context, "reader"), ISSUER, "member");
			login("member");
			assertThat(authorizationService.currentPermissions()).isEmpty();
			assertThatThrownBy(() -> roleManagementService.findRoles("", 1, 20))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			login("admin");
			assertThatThrownBy(
					() -> roleMemberService.revokeRoleMember(roleId(context, "system_admin"), ISSUER, "admin"))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			database.execute(
					"alter table public.ont_operation_audit add constraint reject_test_audit check (operation <> 'ROLE_UPDATED')");
			long version = role.version();
			assertThatThrownBy(
					() -> roleManagementService.updateRole(roleId(context, "reader"), "不能提交", false, version))
				.isInstanceOf(RuntimeException.class);
			assertThat(roleManagementService.findRoles("reader", 1, 20).items().getFirst().name()).isEqualTo("读取者");
			assertThat(database.fetchOne(
					"select resulting_state -> 'permissionCodes' from public.ont_operation_audit where resource_type='ROLE' and resource_id=? and operation='ROLE_PERMISSIONS_UPDATED'",
					roleId(context, "reader"))
				.get(0, String.class)).contains(RoleManagementService.MANAGE_PERMISSION);
			SecurityContextHolder.clearContext();
		});
	}

	/**
	 * 两个连接同时撤销管理员时只能提交一次并保留最后一人。
	 */
	@Test
	void serializesConcurrentAdministratorRevocation() {
		withContext(context -> {
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			var permissionCatalogService = context.getBean(PermissionCatalogService.class);
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			permissionCatalogService.synchronizeCapabilities();
			identityDirectoryService.observe(new AuthenticatedIdentity(ISSUER, "second", "第二管理员"));
			var role = roleMemberService.assignRoleMember(roleId(context, "system_admin"), ISSUER, "second");
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				var tasks = List.of("admin", "second").stream().map(subject -> CompletableFuture.supplyAsync(() -> {
					login("admin");
					try {
						start.await();
						roleMemberService.revokeRoleMember(roleId(context, "system_admin"), ISSUER, subject);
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
				.fetchOne(
						"select count(*) from public.ont_subject_role where role_id=(select id from public.ont_role where code='system_admin')")
				.get(0, Long.class)).isEqualTo(1);
			SecurityContextHolder.clearContext();
		});
	}

	/** 按唯一业务编码获取测试角色ID。 @param context 测试上下文 @param code 角色编码 @return UUID */
	private String roleId(AssertableApplicationContext context, String code) {
		return context.getBean(DSLContext.class)
			.fetchOne("select id from public.ont_role where code=?", code)
			.get(0, UUID.class)
			.toString();
	}

	/** 并发增量成员操作不改聚合版本，重复请求只保留一次审计；删除无需版本。 */
	@Test
	void incrementalMembersAreIdempotentAndDeleteNeedsNoVersion() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			var permissionCatalogService = context.getBean(PermissionCatalogService.class);
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			permissionCatalogService.synchronizeCapabilities();
			identityDirectoryService.observe(new AuthenticatedIdentity(ISSUER, "member", "成员"));
			var role = roleManagementService.createRole("reader", "读取者", true);
			try (var executor = Executors.newFixedThreadPool(2)) {
				var tasks = List.of(1, 2).stream().map(i -> CompletableFuture.runAsync(() -> {
					login("admin");
					try {
						roleMemberService.assignRoleMember(role.id(), ISSUER, "member");
					}
					finally {
						SecurityContextHolder.clearContext();
					}
				}, executor)).toList();
				tasks.forEach(CompletableFuture::join);
			}
			assertThat(roleManagementService.findRoles("reader", 1, 20).items().getFirst().version()).isZero();
			assertThat(context.getBean(DSLContext.class)
				.fetchOne(
						"select count(*) from public.ont_operation_audit where resource_type='ROLE' and resource_id=? and operation='ROLE_MEMBER_ASSIGNED'",
						role.id())
				.get(0, Long.class)).isEqualTo(1);
			roleMemberService.revokeRoleMember(role.id(), ISSUER, "member");
			roleMemberService.revokeRoleMember(role.id(), ISSUER, "member");
			var changed = rolePermissionService.replaceRolePermissions(role.id(), List.of(), 0);
			assertThatThrownBy(() -> rolePermissionService.replaceRolePermissions(role.id(), List.of(), 0))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			roleManagementService.deleteRole(changed.id());
			assertThat(roleManagementService.findRoles("reader", 1, 20).items()).isEmpty();
			SecurityContextHolder.clearContext();
		});
	}

	/** 姓名可检索、关联和更新；同名不同主体仍隔离，缺失名称清空旧值且不丢成员。 */
	@Test
	void synchronizesDisplayNamesWithoutChangingRoleMembership() {
		withContext(context -> {
			var initializer = context.getBean(IdentityInitializationService.class);
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var directory = context.getBean(IdentityDirectoryService.class);
			var roles = context.getBean(RoleManagementService.class);
			var members = context.getBean(RoleMemberService.class);
			directory.observe(new AuthenticatedIdentity(ISSUER, "member-a", "alice", "张三"));
			directory.observe(new AuthenticatedIdentity(ISSUER, "member-b", "bob", "张三"));
			assertThat(directory.findIdentities("张三", 1, 20).items()).hasSize(2);
			var role = roles.createRole("name_test", "名称测试", true);
			members.assignRoleMember(role.id(), ISSUER, "member-a");
			assertThat(members.findRoleMembers(role.id())).singleElement()
				.satisfies(member -> assertThat(member.displayName()).isEqualTo("张三"));
			directory.observe(new AuthenticatedIdentity(ISSUER, "member-a", "alice-new", "李四"));
			assertThat(members.findRoleMembers(role.id())).singleElement().satisfies(member -> {
				assertThat(member.subject()).isEqualTo("member-a");
				assertThat(member.username()).isEqualTo("alice-new");
				assertThat(member.displayName()).isEqualTo("李四");
			});
			directory.observe(new AuthenticatedIdentity(ISSUER, "member-a", "alice-new", ""));
			assertThat(members.findRoleMembers(role.id())).singleElement()
				.satisfies(member -> assertThat(member.displayName()).isEmpty());
			assertThatThrownBy(
					() -> directory.observe(new AuthenticatedIdentity(ISSUER, "member-a", "alice", "长".repeat(256))))
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class);
			directory.observe(new AuthenticatedIdentity("https://untrusted.invalid", "member-a", "alice", "伪造姓名"));
			assertThat(directory.findIdentities("伪造姓名", 1, 20).items()).isEmpty();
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
	 * @since 0.1.0
	 */
	@Configuration(proxyBeanMethods = false)
	@Import({ AccessConfiguration.class, AccessManagementConfiguration.class, SystemInitializationConfiguration.class,
			OperationAuditConfiguration.class })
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
