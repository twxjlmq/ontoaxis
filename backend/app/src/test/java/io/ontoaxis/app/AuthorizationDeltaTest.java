package io.ontoaxis.app;

import org.springframework.context.annotation.ComponentScan;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityInitializationService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.config.BasicConfiguration;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.basic.vo.RolePermissionChangeVO;
import io.ontoaxis.basic.vo.RolePermissionDeltaVO;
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
			RoleDTO role = roleManagementService.createRole("parallel", "并发授权", true, BusinessWriteFixtures.metadata());
			runConcurrently(
					() -> rolePermissionService.grantRolePermissions(role.id(), List.of(ONE),
							BusinessWriteFixtures.metadata()),
					() -> rolePermissionService.grantRolePermissions(role.id(), List.of(TWO),
							BusinessWriteFixtures.metadata()));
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
			RoleDTO role = roleManagementService.createRole("merge", "撤销并合并", true, BusinessWriteFixtures.metadata());
			rolePermissionService.grantRolePermissions(role.id(), List.of(ONE), BusinessWriteFixtures.metadata());
			runConcurrently(
					() -> rolePermissionService.revokeRolePermissions(role.id(), List.of(ONE),
							BusinessWriteFixtures.metadata()),
					() -> rolePermissionService.grantRolePermissions(role.id(), List.of(TWO),
							BusinessWriteFixtures.metadata()));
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
			RoleDTO role = roleManagementService.createRole("idempotent", "幂等授权", true,
					BusinessWriteFixtures.metadata());
			RoleDTO granted = rolePermissionService.grantRolePermissions(role.id(), List.of(ONE),
					BusinessWriteFixtures.metadata());
			long audits = auditCount(context, role.id());
			assertThat(rolePermissionService
				.grantRolePermissions(role.id(), List.of(ONE), BusinessWriteFixtures.metadata())
				.version()).isEqualTo(granted.version());
			assertThat(rolePermissionService
				.revokeRolePermissions(role.id(), List.of(TWO), BusinessWriteFixtures.metadata())
				.version()).isEqualTo(granted.version());
			assertThat(rolePermissionService
				.changeRolePermissions(role.id(), List.of(), List.of(), BusinessWriteFixtures.metadata())
				.version()).isEqualTo(granted.version());
			assertThat(auditCount(context, role.id())).isEqualTo(audits);
			assertThatThrownBy(() -> rolePermissionService.replaceRolePermissions(role.id(), List.of(), role.version(),
					BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(409));
			RoleDTO revoked = rolePermissionService.revokeRolePermissions(role.id(), List.of(ONE),
					BusinessWriteFixtures.metadata());
			assertThat(rolePermissionService
				.revokeRolePermissions(role.id(), List.of(ONE), BusinessWriteFixtures.metadata())
				.version()).isEqualTo(revoked.version());
			assertThat(auditCount(context, role.id())).isEqualTo(audits + 1);
			assertThat(rolePermissionService.findRolePermissions(role.id())).isEmpty();
			assertThatThrownBy(() -> rolePermissionService.replaceRolePermissions(role.id(), List.of(ONE),
					granted.version(), BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(409));
		});
	}

	/** 一次差量的新增和撤销原子提交；审计故障不影响关联与版本，恢复后后续变更可记录。 */
	@Test
	void changesPermissionsAtomicallyDespiteAuditFailure() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			DSLContext database = context.getBean(DSLContext.class);
			RoleDTO created = roleManagementService.createRole("atomic", "原子授权", true,
					BusinessWriteFixtures.metadata());
			RoleDTO before = rolePermissionService.grantRolePermissions(created.id(), List.of(ONE),
					BusinessWriteFixtures.metadata());
			long audits = auditCount(context, before.id());
			database.execute(
					"alter table sys_change_audit_log add constraint reject_delta_audit check (operation <> 'ROLE_PERMISSIONS_CHANGED')");
			rolePermissionService.changeRolePermissions(before.id(), List.of(TWO), List.of(ONE),
					BusinessWriteFixtures.metadata());
			assertThat(rolePermissionService.findRolePermissions(before.id())).containsExactly(TWO);
			assertThat(currentRole(roleManagementService, before).version()).isEqualTo(before.version() + 1);
			assertThat(auditCount(context, before.id())).isEqualTo(audits);
			database.execute("alter table sys_change_audit_log drop constraint reject_delta_audit");
			RoleDTO after = rolePermissionService.changeRolePermissions(before.id(), List.of(ONE), List.of(TWO),
					BusinessWriteFixtures.metadata());
			assertThat(after.version()).isEqualTo(before.version() + 2);
			assertThat(rolePermissionService.findRolePermissions(before.id())).containsExactly(ONE);
			assertThat(auditCount(context, before.id())).isEqualTo(audits + 1);
		});
	}

	/** 不带版本不能绕过身份、管理权限、内置角色和委派范围检查。 */
	@Test
	void rejectsInvalidAndUnauthorizedDeltas() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			var entry = context.getBean(io.ontoaxis.basic.controller.RolePermissionController.class);
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			RoleDTO target = roleManagementService.createRole("target", "目标角色", true, BusinessWriteFixtures.metadata());
			assertThatThrownBy(() -> rolePermissionService.changeRolePermissions(target.id(), List.of(ONE),
					List.of(ONE), BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(400));
			assertThatThrownBy(() -> rolePermissionService.grantRolePermissions(target.id(),
					List.of("unknown:permission"), BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(400));
			assertThatThrownBy(() -> rolePermissionService.grantRolePermissions(roleId(context, "system_admin"),
					List.of(ONE), BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
			RoleDTO manager = roleManagementService.createRole("limited", "受限管理者", true,
					BusinessWriteFixtures.metadata());
			rolePermissionService.grantRolePermissions(manager.id(), List.of(RolePermissions.MANAGE_PERMISSION, ONE),
					BusinessWriteFixtures.metadata());
			identityDirectoryService.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "limited", "受限管理者"));
			roleMemberService.assignRoleMembers(manager.id(), ISSUER, List.of("limited"),
					BusinessWriteFixtures.metadata());
			login("limited");
			assertThatThrownBy(
					() -> entry.grant(target.id(), new io.ontoaxis.basic.vo.RolePermissionDeltaVO(List.of(TWO))))
				.isInstanceOf(org.springframework.security.authorization.AuthorizationDeniedException.class);
			rolePermissionService.grantRolePermissions(target.id(), List.of(ONE), BusinessWriteFixtures.metadata());
			assertThatThrownBy(() -> entry.change(target.id(),
					new io.ontoaxis.basic.vo.RolePermissionChangeVO(List.of(TWO), List.of(ONE))))
				.isInstanceOf(org.springframework.security.authorization.AuthorizationDeniedException.class);
			login("ordinary");
			assertThatThrownBy(
					() -> entry.revoke(target.id(), new io.ontoaxis.basic.vo.RolePermissionDeltaVO(List.of(ONE))))
				.isInstanceOf(org.springframework.security.authorization.AuthorizationDeniedException.class);
			SecurityContextHolder.clearContext();
			assertThatThrownBy(
					() -> entry.grant(target.id(), new io.ontoaxis.basic.vo.RolePermissionDeltaVO(List.of(ONE))))
				.isInstanceOf(
						org.springframework.security.authentication.AuthenticationCredentialsNotFoundException.class);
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
	private RoleDTO currentRole(RoleManagementService roleManagementService, RoleDTO role) {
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
			.fetchOne("select count(*) from sys_change_audit_log where resource_type='ROLE' and resource_id=?", roleId)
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
			.fetchOne("select id::text from sys_role where code=?", code)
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
						HibernateJpaAutoConfiguration.class, PersistenceExceptionTranslationAutoConfiguration.class,
						DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class,
						JooqAutoConfiguration.class, FlywayAutoConfiguration.class))
				.withBean(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class,
						AccessManagementTest.ScopeDirectory::new)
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
					identityDirectoryService.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "second", "第二管理员"));
					roleMemberService.assignRoleMembers(roleId(context, "system_admin"), ISSUER, List.of("second"),
							BusinessWriteFixtures.metadata());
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
	@ComponentScan("io.ontoaxis.access.service.impl")
	@Import({ io.ontoaxis.web.config.CapabilityConfiguration.class,
			io.ontoaxis.basic.controller.RolePermissionController.class, BasicConfiguration.class,
			io.ontoaxis.access.config.IdentityPlatformConfiguration.class,
			io.ontoaxis.access.config.PermissionInterceptionConfiguration.class })
	static class TestConfiguration {

		@Bean
		TestPermissionController testPermissionController() {
			return new TestPermissionController();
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

	/**
	 * 提供实际映射的测试权限来源。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@org.springframework.web.bind.annotation.RestController
	static class TestPermissionController {

		/** 测试权限一的真实入口。 */
		@org.springframework.web.bind.annotation.GetMapping("/test/one")
		@io.ontoaxis.core.security.permission.RequiresPermission(value = ONE, label = "测试权限一")
		public void one() {
		}

		/** 测试权限二的真实入口。 */
		@org.springframework.web.bind.annotation.GetMapping("/test/two")
		@io.ontoaxis.core.security.permission.RequiresPermission(value = TWO, label = "测试权限二")
		public void two() {
		}

	}

}
