package io.ontoaxis.app;

import java.util.List;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.ModuleCapabilityProvider;
import io.ontoaxis.system.config.MenuConfiguration;
import io.ontoaxis.system.config.OperationAuditConfiguration;
import io.ontoaxis.system.controller.MenuController;
import io.ontoaxis.system.service.Menu;
import io.ontoaxis.system.service.MenuCommand;
import io.ontoaxis.system.service.MenuService;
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
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 在真实 PostgreSQL 上验证菜单约束、导航过滤、乐观并发和事务审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class MenuManagementTest {

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"));

	/**
	 * 每项用例只重置临时容器中的测试 schema。
	 */
	@BeforeEach
	void reset() {
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.cleanDisabled(false)
			.load()
			.clean();
	}

	/**
	 * 种子、元数据描述实际写入数据库。
	 */
	@Test
	void migratesMenuTreeAndDescriptions() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			assertThat(context.getBean(MenuService.class).listMenus()).hasSize(3);
			assertThat(dsl.fetch(
					"select tablename from pg_tables where schemaname='public' and tablename in ('ont_initialization_state','ont_menu','ont_menu_write_lock','ont_operation_audit')")
				.getValues(0, String.class)).containsExactlyInAnyOrder("ont_initialization_state", "ont_menu",
						"ont_menu_write_lock", "ont_operation_audit");
			assertThat(dsl.fetchOne(
					"select count(*) from pg_tables where schemaname='public' and (tablename like 'system_%' or tablename like 'access_%')")
				.get(0, Integer.class)).isZero();
			assertThat(dsl.fetchOne(
					"select count(*) from pg_attribute where attrelid='public.ont_menu'::regclass and attnum>0 and not attisdropped and col_description(attrelid,attnum) is null")
				.get(0, Integer.class)).isZero();
		});
	}

	/**
	 * 编辑仍拒绝旧版本，HTTP删除无需请求体或版本并保留引用保护。
	 */
	@Test
	void enforcesVersionsAndChildReferences() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			Menu menu = service.create(directory(null, "新增目录", null));
			Menu updated = service.update(menu.id(), directory(null, "修改目录", 0));
			assertThat(updated.version()).isEqualTo(1);
			assertThatThrownBy(() -> service.update(menu.id(), directory(null, "过期", 0))).hasMessageContaining("其他操作");
			assertThatThrownBy(() -> service.delete("system")).hasMessageContaining("子菜单");
			assertThatCode(() -> MockMvcBuilders.standaloneSetup(new MenuController(service))
				.build()
				.perform(post("/api/system/menu/{id}/delete", menu.id()))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))).doesNotThrowAnyException();
			assertThat(service.listMenus()).hasSize(3);
			DSLContext database = context.getBean(DSLContext.class);
			var createdAudit = database.fetchOne(
					"select actor_issuer,actor_subject,resulting_state->'parentId' as parent, (select count(*) from jsonb_object_keys(resulting_state)) as fields from public.ont_operation_audit where resource_type='MENU' and operation='CREATE'");
			assertThat(createdAudit.get("actor_issuer", String.class)).isEqualTo("https://idp.invalid/realms/test");
			assertThat(createdAudit.get("actor_subject", String.class)).isEqualTo("menu-admin");
			assertThat(createdAudit.get("parent", String.class)).isEqualTo("null");
			assertThat(createdAudit.get("fields", Integer.class)).isEqualTo(9);

			assertThat(context.getBean(DSLContext.class)
				.fetchOne("select count(*) from public.ont_operation_audit where resource_type='MENU'")
				.get(0, Integer.class)).isEqualTo(3);
		});
	}

	/** 新图标可创建和回读；未知名称、远程地址及脚本仍被拒绝。 */
	@Test
	void acceptsOfflineLucideCatalogAndRejectsUnknownIcons() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			Menu created = service
				.create(new MenuCommand(null, "DIRECTORY", "图标测试", "lucide:database", 0, true, null, null));
			assertThat(created.icon()).isEqualTo("lucide:database");
			for (String invalidIcon : List.of("lucide:unknown-not-real", "https://example.com/icon.svg",
					"<svg onload=alert(1)>")) {
				assertThatThrownBy(() -> service
					.create(new MenuCommand(null, "DIRECTORY", "拒绝", invalidIcon, 0, true, null, null)))
					.hasMessageContaining("图标");
			}
		});
	}

	/**
	 * 校验全部后代，禁止成环、无效父级、未知入口和越界深度。
	 */
	@Test
	void rejectsInvalidTreesAndInputs() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			Menu parent = service.create(directory(null, "父目录", null));
			Menu child = service.create(directory(parent.id(), "子目录", null));
			assertThatThrownBy(() -> service.update(parent.id(), directory(child.id(), "环", 0)))
				.hasMessageContaining("循环");
			assertThatThrownBy(() -> service.create(directory("missing", "无效父级", null))).hasMessageContaining("父菜单");
			assertThatThrownBy(() -> service.create(directory("system-menus", "无效父级", null)))
				.hasMessageContaining("父菜单");
			assertThatThrownBy(
					() -> service.create(new MenuCommand(null, "ENTRY", "未知", "Setting", 0, true, "unknown", null)))
				.hasMessageContaining("已注册");
			assertThatThrownBy(
					() -> service.create(new MenuCommand(null, "DIRECTORY", "无效", "<script>", 0, true, null, null)))
				.hasMessageContaining("图标");
			String id = child.id();
			for (int depth = 3; depth <= 8; depth++)
				id = service.create(directory(id, "目录" + depth, null)).id();
			String deepest = id;
			assertThatThrownBy(() -> service.create(directory(deepest, "第九层", null))).hasMessageContaining("8层");
			assertThatThrownBy(() -> service.update(parent.id(), directory("system", "移动超深子树", 0)))
				.hasMessageContaining("8层");
		});
	}

	/** 页面不能成为根应用，必须归属应用或分组。 */
	@Test
	void requiresApplicationAncestorForPages() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			assertThatThrownBy(() -> service
				.create(new MenuCommand(null, "ENTRY", "根页面", "Setting", 0, true, "system.menus", null)))
				.hasMessageContaining("页面必须");
		});
	}

	/** 旧版本允许的多个根页面可逐个归入应用，不能被其他尚未整理的根页面阻塞。 */
	@Test
	void reparentsExistingRootPagesIndependently() {
		withContext(context -> {
			DSLContext database = context.getBean(DSLContext.class);
			database.execute("insert into public.ont_menu values "
					+ "('legacy-a',null,'ENTRY','旧页面A','Setting',30,true,'system.menus',0),"
					+ "('legacy-b',null,'ENTRY','旧页面B','Setting',40,true,'system.menus',0)");
			MenuService service = context.getBean(MenuService.class);
			Menu updated = service.update("legacy-a",
					new MenuCommand("system", "ENTRY", "旧页面A", "Setting", 30, true, "system.menus", 0));
			assertThat(updated.parentId()).isEqualTo("system");
			assertThat(service.navigation()).extracting(Menu::id).contains("legacy-a").doesNotContain("legacy-b");
		});
	}

	/**
	 * 一次权限快照过滤导航，空目录和停用父级隐藏，撤权后即时消失。
	 */
	@Test
	void filtersNavigationAndRechecksPermissions() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			AuthorizationService authorization = context.getBean(AuthorizationService.class);
			service.create(directory(null, "空目录", null));
			assertThat(service.navigation()).extracting(Menu::id).containsExactly("system-menus", "system");
			when(authorization.currentPermissions()).thenReturn(Set.of());
			assertThat(service.navigation()).isEmpty();
			when(authorization.currentPermissions()).thenReturn(Set.of(MenuService.MANAGE_PERMISSION));
			service.update("system", new MenuCommand(null, "DIRECTORY", "系统管理", "Setting", 100, false, null, 0));
			assertThat(service.navigation()).isEmpty();
			doThrow(new IllegalStateException("权限拒绝")).when(authorization)
				.checkPermission(MenuService.MANAGE_PERMISSION, false);
			doThrow(new IllegalStateException("权限拒绝")).when(authorization)
				.checkPermission(MenuService.MANAGE_PERMISSION, true);
			assertThatThrownBy(service::listMenus).hasMessageContaining("拒绝");
			assertThatThrownBy(() -> service.create(directory(null, "拒绝写入", null))).hasMessageContaining("拒绝");
		});
	}

	/**
	 * 审计失败必须回滚菜单，修复后可重试。
	 */
	@Test
	void rollsBackWhenAuditFails() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			MenuService service = context.getBean(MenuService.class);
			dsl.execute(
					"alter table public.ont_operation_audit add constraint reject_audit check (resource_type <> 'MENU' OR operation <> 'CREATE')");
			assertThatThrownBy(() -> service.create(directory(null, "回滚", null))).isInstanceOf(RuntimeException.class);
			assertThat(service.listMenus()).hasSize(3);
			assertThat(dsl.fetchOne("select count(*) from public.ont_operation_audit where resource_type='MENU'")
				.get(0, Integer.class)).isZero();
			dsl.execute("alter table public.ont_operation_audit drop constraint reject_audit");
			assertThat(service.create(directory(null, "恢复", null))).isNotNull();
		});
	}

	/**
	 * 接近上限的两个连接并发写入只能成功一个，树锁防止越界。
	 */
	@Test
	void serializesConcurrentCapacityChecks() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			dsl.execute(
					"insert into public.ont_menu select 'bulk-' || i,null,'DIRECTORY','目录','Folder',0,true,null,0 from generate_series(1,496) i");
			MenuService service = context.getBean(MenuService.class);
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				List<CompletableFuture<Boolean>> tasks = java.util.stream.IntStream.range(0, 2)
					.mapToObj(index -> CompletableFuture.supplyAsync(() -> {
						login();
						try {
							start.await();
							service.create(directory(null, "并发" + index, null));
							return true;
						}
						catch (InterruptedException exception) {
							Thread.currentThread().interrupt();
							throw new IllegalStateException(exception);
						}
						catch (io.ontoaxis.platform.web.BusinessException exception) {
							return false;
						}
						finally {
							SecurityContextHolder.clearContext();
						}
					}, executor))
					.toList();
				start.countDown();
				assertThat(tasks.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count())
					.isEqualTo(1);
			}
			assertThat(service.listMenus()).hasSize(500);
		});
	}

	/**
	 * 并发互相设置父级时全局树锁仅允许一项成功，不能形成环。
	 */
	@Test
	void serializesConcurrentCycleChecks() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			Menu first = service.create(directory(null, "甲", null));
			Menu second = service.create(directory(null, "乙", null));
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				List<CompletableFuture<Boolean>> tasks = java.util.stream.IntStream.range(0, 2)
					.mapToObj(index -> CompletableFuture.supplyAsync(() -> {
						login();
						try {
							start.await();
							Menu own = index == 0 ? first : second;
							Menu other = index == 0 ? second : first;
							service.update(own.id(), directory(other.id(), own.name(), 0));
							return true;
						}
						catch (InterruptedException exception) {
							Thread.currentThread().interrupt();
							throw new IllegalStateException(exception);
						}
						catch (io.ontoaxis.platform.web.BusinessException exception) {
							return false;
						}
						finally {
							SecurityContextHolder.clearContext();
						}
					}, executor))
					.toList();
				start.countDown();
				assertThat(tasks.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count())
					.isEqualTo(1);
			}
		});
	}

	/**
	 * 缺少数据库上下文时仍注册受控能力，但读取菜单失败关闭。
	 */
	@Test
	void keepsCapabilityCatalogWithoutDatabase() {
		new ApplicationContextRunner().withUserConfiguration(TestConfiguration.class).run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(context.getBean(CapabilityRegistry.class).entries()).hasSize(1);
			assertThatThrownBy(() -> context.getBean(MenuService.class).navigation())
				.isInstanceOf(io.ontoaxis.platform.web.BusinessException.class)
				.hasMessageContaining("数据库");
		});
	}

	/** 建立仅测试使用的已验证OIDC主体，统一审计保存稳定issuer和subject。 */
	private void login() {
		OidcIdToken token = new OidcIdToken("test", Instant.now(), Instant.now().plusSeconds(300),
				Map.of("iss", "https://idp.invalid/realms/test", "sub", "menu-admin"));
		DefaultOidcUser user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), token);
		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(user, "", user.getAuthorities()));
	}

	/**
	 * 构造目录输入。
	 * @param parent 父级
	 * @param name 名称
	 * @param version 版本
	 * @return 输入
	 */
	private MenuCommand directory(String parent, String name, Integer version) {
		return new MenuCommand(parent, "DIRECTORY", name, "Folder", 0, true, null, version);
	}

	/**
	 * 装配真实事务和模块用例。
	 * @param assertions 业务断言
	 */
	private void withContext(Consumer<AssertableApplicationContext> assertions) {
		login();
		try {
			new ApplicationContextRunner()
				.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
						DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class,
						JooqAutoConfiguration.class, FlywayAutoConfiguration.class))
				.withUserConfiguration(TestConfiguration.class)
				.withPropertyValues("spring.datasource.url=" + postgres.getJdbcUrl(),
						"spring.datasource.username=" + postgres.getUsername(),
						"spring.datasource.password=" + postgres.getPassword())
				.run(context -> {
					assertThat(context).hasNotFailed();
					assertions.accept(context);
				});
		}
		finally {
			SecurityContextHolder.clearContext();
		}
	}

	/**
	 * 装配菜单模块及可控制的授权边界，数据库和Spring事务均使用真实实现。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 *
	 */
	@Configuration(proxyBeanMethods = false)
	@Import({ MenuConfiguration.class, OperationAuditConfiguration.class })
	static class TestConfiguration {

		/**
		 * 模拟实时授权边界。
		 * @return 可撤销的权限服务
		 */
		@Bean
		AuthorizationService authorizationService() {
			AuthorizationService authorization = mock(AuthorizationService.class);
			when(authorization.currentPermissions()).thenReturn(Set.of(MenuService.MANAGE_PERMISSION));
			return authorization;
		}

		/**
		 * 创建生产能力目录。
		 * @param providers 模块声明
		 * @return 目录
		 */
		@Bean
		CapabilityRegistry capabilityRegistry(List<ModuleCapabilityProvider> providers) {
			return new CapabilityRegistry(providers);
		}

	}

}
