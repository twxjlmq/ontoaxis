package io.ontoaxis.app;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import io.ontoaxis.access.config.AccessConfiguration;
import io.ontoaxis.system.config.OperationAuditConfiguration;
import io.ontoaxis.access.config.AccessManagementConfiguration;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.access.service.RoleMemberService;
import io.ontoaxis.access.service.IdentityDirectoryService;
import io.ontoaxis.access.service.support.PermissionCatalogService;
import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.ModuleCapabilityProvider;
import io.ontoaxis.platform.capability.NavigationEntry;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.IdentityInitializationService;
import io.ontoaxis.platform.web.BusinessException;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 使用隔离 PostgreSQL 验证授权差量的并发合并、幂等、委派与同事务审计。
 * <p>
 * 通过真实配置获取代理 Service，不依赖仓储构造器，也不访问部署数据库。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class AuthorizationDeltaTest {

	private static final String ISSUER = "https://idp.invalid/realms/test";

	private static final String ONE = "test:permission:one";

	private static final String TWO = "test:permission:two";

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"))
		.withDatabaseName("authorization_delta_test")
		.withUsername("delta_test")
		.withPassword(UUID.randomUUID().toString());

	/** 每个测试只清理当前临时容器中的 schema。 */
	@BeforeEach
	void reset() {
		SecurityContextHolder.clearContext();
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.cleanDisabled(false)
			.load()
			.clean();
	}

	/** 两名管理员从同一初始快照并发添加不同权限，结果保留两个增量。 */
	@Test
	void mergesConcurrentGrantsFromDifferentAdministrators() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			RoleView role = roleManagementService.createRole("parallel", "并发授权", true);
			runConcurrently(() -> rolePermissionService.grantRolePermissions(role.id(), List.of(ONE)),
					() -> rolePermissionService.grantRolePermissions(role.id(), List.of(TWO)));
			assertThat(rolePermissionService.findRolePermissions(role.id())).containsExactlyInAnyOrder(ONE, TWO);
			assertThat(currentRole(roleManagementService, role).version()).isEqualTo(role.version() + 2);
			assertThat(auditCount(context, role.id())).isEqualTo(3);
		});
	}

	/** 撤销旧权限与另一管理员新增权限并发时，不覆盖无关的新权限。 */
	@Test
	void revokingOnePermissionPreservesConcurrentGrant() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			RoleView role = roleManagementService.createRole("merge", "撤销并合并", true);
			rolePermissionService.grantRolePermissions(role.id(), List.of(ONE));
			runConcurrently(() -> rolePermissionService.revokeRolePermissions(role.id(), List.of(ONE)),
					() -> rolePermissionService.grantRolePermissions(role.id(), List.of(TWO)));
			assertThat(rolePermissionService.findRolePermissions(role.id())).containsExactly(TWO);
			assertThat(currentRole(roleManagementService, role).version()).isEqualTo(3);
		});
	}

	/** 重复增删不产生版本和审计变化，真实差量后旧全量替换必须冲突。 */
	@Test
	void keepsNoOpsIdempotentAndRejectsStaleReplacement() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			RoleView role = roleManagementService.createRole("idempotent", "幂等授权", true);
			RoleView granted = rolePermissionService.grantRolePermissions(role.id(), List.of(ONE));
			long audits = auditCount(context, role.id());
			assertThat(rolePermissionService.grantRolePermissions(role.id(), List.of(ONE)).version())
				.isEqualTo(granted.version());
			assertThat(rolePermissionService.revokeRolePermissions(role.id(), List.of(TWO)).version())
				.isEqualTo(granted.version());
			assertThat(rolePermissionService.changeRolePermissions(role.id(), List.of(), List.of()).version())
				.isEqualTo(granted.version());
			assertThat(auditCount(context, role.id())).isEqualTo(audits);
			assertThatThrownBy(() -> rolePermissionService.replaceRolePermissions(role.id(), List.of(), role.version()))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(409));
			RoleView revoked = rolePermissionService.revokeRolePermissions(role.id(), List.of(ONE));
			assertThat(rolePermissionService.revokeRolePermissions(role.id(), List.of(ONE)).version())
				.isEqualTo(revoked.version());
			assertThat(auditCount(context, role.id())).isEqualTo(audits + 1);
			assertThat(rolePermissionService.findRolePermissions(role.id())).isEmpty();
			assertThatThrownBy(
					() -> rolePermissionService.replaceRolePermissions(role.id(), List.of(ONE), granted.version()))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(409));
		});
	}

	/** 一次差量的新增和撤销原子提交；审计故障回滚关联与版本后仍可重试。 */
	@Test
	void changesPermissionsAtomicallyAndRollsBackAuditFailure() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			DSLContext database = context.getBean(DSLContext.class);
			RoleView created = roleManagementService.createRole("atomic", "原子授权", true);
			RoleView before = rolePermissionService.grantRolePermissions(created.id(), List.of(ONE));
			long audits = auditCount(context, before.id());
			database.execute(
					"alter table public.ont_operation_audit add constraint reject_delta_audit check (operation <> 'ROLE_PERMISSIONS_CHANGED')");
			assertThatThrownBy(
					() -> rolePermissionService.changeRolePermissions(before.id(), List.of(TWO), List.of(ONE)))
				.isInstanceOf(RuntimeException.class);
			assertThat(rolePermissionService.findRolePermissions(before.id())).containsExactly(ONE);
			assertThat(currentRole(roleManagementService, before).version()).isEqualTo(before.version());
			assertThat(auditCount(context, before.id())).isEqualTo(audits);
			database.execute("alter table public.ont_operation_audit drop constraint reject_delta_audit");
			RoleView after = rolePermissionService.changeRolePermissions(before.id(), List.of(TWO), List.of(ONE));
			assertThat(after.version()).isEqualTo(before.version() + 1);
			assertThat(rolePermissionService.findRolePermissions(before.id())).containsExactly(TWO);
			assertThat(auditCount(context, before.id())).isEqualTo(audits + 1);
		});
	}

	/** 不带版本不能绕过身份、管理权限、内置角色和委派范围检查。 */
	@Test
	void rejectsInvalidAndUnauthorizedDeltas() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			RoleView target = roleManagementService.createRole("target", "目标角色", true);
			assertThatThrownBy(
					() -> rolePermissionService.changeRolePermissions(target.id(), List.of(ONE), List.of(ONE)))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(400));
			assertThatThrownBy(
					() -> rolePermissionService.grantRolePermissions(target.id(), List.of("unknown:permission")))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(400));
			assertThatThrownBy(
					() -> rolePermissionService.grantRolePermissions(roleId(context, "system_admin"), List.of(ONE)))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
			RoleView manager = roleManagementService.createRole("limited", "受限管理者", true);
			rolePermissionService.grantRolePermissions(manager.id(),
					List.of(RoleManagementService.MANAGE_PERMISSION, ONE));
			identityDirectoryService.observe(new AuthenticatedIdentity(ISSUER, "limited", "受限管理者"));
			roleMemberService.assignRoleMember(manager.id(), ISSUER, "limited");
			login("limited");
			assertThatThrownBy(() -> rolePermissionService.grantRolePermissions(target.id(), List.of(TWO)))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
			rolePermissionService.grantRolePermissions(target.id(), List.of(ONE));
			assertThatThrownBy(
					() -> rolePermissionService.changeRolePermissions(target.id(), List.of(TWO), List.of(ONE)))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
			login("ordinary");
			assertThatThrownBy(() -> rolePermissionService.revokeRolePermissions(target.id(), List.of(ONE)))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
			SecurityContextHolder.clearContext();
			assertThatThrownBy(() -> rolePermissionService.grantRolePermissions(target.id(), List.of(ONE)))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(401));
			login("admin");
			assertThat(rolePermissionService.findRolePermissions(target.id())).containsExactly(ONE);
			assertThat(currentRole(roleManagementService, target).version()).isEqualTo(1);
			assertThat(auditCount(context, target.id())).isEqualTo(2);
		});
	}

	/**
	 * 使用不同管理员的线程安全上下文同时启动两个写用例。
	 * @param first 第一位管理员的写用例
	 * @param second 第二位管理员的写用例
	 */
	private void runConcurrently(Runnable first, Runnable second) {
		CountDownLatch start = new CountDownLatch(1);
		try (var executor = Executors.newFixedThreadPool(2)) {
			List<CompletableFuture<Void>> tasks = IntStream.range(0, 2)
				.mapToObj(index -> CompletableFuture.runAsync(() -> {
					login(index == 0 ? "admin" : "second");
					try {
						start.await();
						(index == 0 ? first : second).run();
					}
					catch (InterruptedException exception) {
						Thread.currentThread().interrupt();
						throw new IllegalStateException(exception);
					}
					finally {
						SecurityContextHolder.clearContext();
					}
				}, executor))
				.toList();
			start.countDown();
			tasks.forEach(CompletableFuture::join);
		}
	}

	/**
	 * 按角色ID取得最新版本，避免依赖仓储接口。
	 * @param roleManagementService 角色定义管理服务
	 * @param role 已有角色
	 * @return 当前角色投影
	 */
	private RoleView currentRole(RoleManagementService roleManagementService, RoleView role) {
		return roleManagementService.findRoles(role.code(), 1, 20)
			.items()
			.stream()
			.filter(candidate -> candidate.id().equals(role.id()))
			.findFirst()
			.orElseThrow();
	}

	/**
	 * 读取当前角色的成功审计数，ID只通过绑定值转换。
	 * @param context 隔离上下文
	 * @param roleId 公开字符串ID
	 * @return 成功审计条数
	 */
	private long auditCount(AssertableApplicationContext context, String roleId) {
		return context.getBean(DSLContext.class)
			.fetchOne("select count(*) from public.ont_operation_audit where resource_type='ROLE' and resource_id=?",
					roleId)
			.get(0, Long.class);
	}

	/**
	 * 从唯一编码解析测试种子ID，不绑定随机UUID值。
	 * @param context 隔离上下文
	 * @param code 角色编码
	 * @return 字符串ID
	 */
	private String roleId(AssertableApplicationContext context, String code) {
		return context.getBean(DSLContext.class)
			.fetchOne("select id::text from public.ont_role where code=?", code)
			.get(0, String.class);
	}

	/**
	 * 只在测试中建立模拟已验证的OIDC身份，生产服务仍执行实际授权查询。
	 * @param subject 稳定主体
	 */
	private void login(String subject) {
		OidcIdToken token = new OidcIdToken("test", Instant.now(), Instant.now().plusSeconds(300),
				Map.of("iss", ISSUER, "sub", subject));
		DefaultOidcUser user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), token);
		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(user, "", user.getAuthorities()));
	}

	/**
	 * 装配真实PG、事务与授权目录，初始化两名管理员后执行断言。
	 * @param assertions 业务断言
	 */
	private void withContext(Consumer<AssertableApplicationContext> assertions) {
		try {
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
					context.getBean(IdentityInitializationService.class)
						.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
					login("admin");
					var roleMemberService = context.getBean(RoleMemberService.class);
					var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
					var permissionCatalogService = context.getBean(PermissionCatalogService.class);
					permissionCatalogService.synchronizeCapabilities();
					identityDirectoryService.observe(new AuthenticatedIdentity(ISSUER, "second", "第二管理员"));
					roleMemberService.assignRoleMember(roleId(context, "system_admin"), ISSUER, "second");
					assertions.accept(context);
				});
		}
		finally {
			SecurityContextHolder.clearContext();
		}
	}

	/**
	 * 提供受控权限声明和无需外部网络的可信身份源。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@Configuration(proxyBeanMethods = false)
	@Import({ AccessConfiguration.class, AccessManagementConfiguration.class, SystemInitializationConfiguration.class,
			OperationAuditConfiguration.class })
	static class TestConfiguration {

		/**
		 * 创建差量用例需要的测试权限。
		 * @return 可信模块声明
		 */
		@Bean
		ModuleCapabilityProvider testCapabilities() {
			return new ModuleCapabilityProvider() {
				@Override
				public List<PermissionDefinition> permissions() {
					return List.of(new PermissionDefinition(ONE, "测试权限一", "test"),
							new PermissionDefinition(TWO, "测试权限二", "test"));
				}

				@Override
				public List<NavigationEntry> entries() {
					return List.of();
				}
			};
		}

		/**
		 * 汇总可信测试能力。
		 * @param providers 模块提供者
		 * @return 能力目录
		 */
		@Bean
		CapabilityRegistry capabilityRegistry(List<ModuleCapabilityProvider> providers) {
			return new CapabilityRegistry(providers);
		}

		/**
		 * 创建无网络发现的可信身份源。
		 * @return 注册仓库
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
