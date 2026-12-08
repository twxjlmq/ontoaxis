package io.ontoaxis.app;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.access.config.PermissionInterceptionConfiguration;
import io.ontoaxis.access.security.permission.PermissionAdvisor;
import io.ontoaxis.access.service.impl.DefaultAuthorizationService;
import io.ontoaxis.access.service.impl.OidcIdentityProvider;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.dto.PermissionResourceDTO;
import io.ontoaxis.platform.security.authorization.AuthorizationService;
import io.ontoaxis.platform.security.authorization.PermissionResourceDataProvider;
import io.ontoaxis.platform.security.context.CheckedEntryContext;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.capability.MenuPermissions;
import io.ontoaxis.system.capability.OperationTypePermissions;
import io.ontoaxis.system.capability.RolePermissions;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.service.PermissionCatalogService;
import io.ontoaxis.system.service.impl.DefaultIdentityDirectoryService;
import io.ontoaxis.system.service.impl.DefaultMenuService;
import io.ontoaxis.system.service.impl.DefaultRoleManagementService;
import io.ontoaxis.system.service.impl.DefaultRoleMemberService;
import io.ontoaxis.system.service.impl.DefaultRolePermissionService;
import org.junit.jupiter.api.Test;

import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证真实 Spring 代理中的事务顺序、实时撤权、接口声明及失败关闭。
 * <p>
 * 此处只使用轻量事务管理器观察代理顺序；数据库并发、回滚由隔离 PostgreSQL 集成测试覆盖。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class PermissionInterceptionTest {

	private static final String PERMISSION = "system:menu:read";

	private final ApplicationContextRunner contexts = new ApplicationContextRunner()
		.withUserConfiguration(PermissionInterceptionConfiguration.class, TestConfiguration.class);

	/** 权限判定不拥有事务；业务自行声明的事务仍包围业务方法。 */
	@Test
	void checksPermissionWithoutOwningBusinessTransaction() {
		this.contexts.run(context -> {

			var repository = context.getBean(RolePermissionRepository.class);
			assertThat(context.getBean(GuardedController.class).write()).isEqualTo("written");
			org.mockito.Mockito.verify(repository, org.mockito.Mockito.times(2)).findEffectivePermissionCodes(any());
			assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
		});
	}

	/** 同一代理每次重新查询授权，撤权后目标方法不能执行。 */
	@Test
	void rechecksRevokedPermissionAndRejectsBeforeBody() {
		this.contexts.run(context -> {
			var service = context.getBean(GuardedController.class);
			assertThat(service.read()).isEqualTo("read");
			when(context.getBean(RolePermissionRepository.class).findEffectivePermissionCodes(any()))
				.thenReturn(Set.of());
			assertThatThrownBy(service::read).isInstanceOf(BusinessException.class).hasMessageContaining("没有操作权限");
			assertThatThrownBy(service::write).isInstanceOf(BusinessException.class);
			assertThat(service.calls()).isEqualTo(1);
			assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
		});
	}

	/** 权限判定不要求业务事务，非持久化操作亦可独立授权。 */
	@Test
	void permitsAuthorizedJudgementWithoutBusinessTransaction() {
		this.contexts.run(context -> {
			var service = context.getBean(GuardedController.class);
			assertThat(service.writeWithoutTransaction()).isEqualTo("authorized");
			assertThat(service.calls()).isEqualTo(1);
		});
	}

	/** 接口声明和实现声明均由真实自动代理识别。 */
	@Test
	void supportsInterfaceDeclaration() {
		this.contexts.run(context -> {
			when(context.getBean(RolePermissionRepository.class).findEffectivePermissionCodes(any()))
				.thenReturn(Set.of());
			assertThatThrownBy(context.getBean(InterfaceGuard.class)::read).isInstanceOf(BusinessException.class);
		});
	}

	/** 缺失授权实现时不能用空实现或缺省权限放行。 */
	@Test
	void rejectsMissingEvaluator() {
		new ApplicationContextRunner().withUserConfiguration(PermissionInterceptionConfiguration.class)
			.withBean(BusinessService.class)
			.withBean(GuardedController.class)
			.run(context -> assertThatThrownBy(context.getBean(GuardedController.class)::read)
				.isInstanceOf(NoSuchBeanDefinitionException.class));
	}

	/** 越权编码不能以错误配置绕过权限解析。 */
	@Test
	void rejectsMalformedPermissionDeclaration() {
		this.contexts.run(context -> {
			var service = context.getBean(GuardedController.class);
			assertThatThrownBy(service::invalid).hasMessageContaining("编码不合法");
			assertThat(service.calls()).isZero();
		});
	}

	/** 强制使用类代理时也须识别接口声明，避免代理模式改变导致漏检。 */
	@Test
	void supportsInterfaceDeclarationWithClassProxy() {
		this.contexts.run(context -> {
			when(context.getBean(RolePermissionRepository.class).findEffectivePermissionCodes(any()))
				.thenReturn(Set.of());
			var factory = new ProxyFactory(new InterfaceGuardService());
			factory.setProxyTargetClass(true);
			factory.addAdvisor(context.getBean(PermissionAdvisor.class));
			var service = (InterfaceGuard) factory.getProxy();
			assertThatThrownBy(service::read).isInstanceOf(BusinessException.class);
		});
	}

	/** 所有真实管理HTTP入口声明精确功能权限和目标参数。 */
	@Test
	void coversEveryPublicManagementEntry() {
		Map<String, String> expected = Map.ofEntries(
				Map.entry("IdentityDirectoryController.list", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("IdentityPlatformController.users", RolePermissions.MANAGE_PERMISSION),
				Map.entry("IdentityPlatformController.departments", RolePermissions.MANAGE_PERMISSION),
				Map.entry("MenuAuthorizationController.list", RolePermissions.MANAGE_PERMISSION),
				Map.entry("MenuController.list", MenuPermissions.READ_PERMISSION),
				Map.entry("MenuController.typeOptions", MenuPermissions.READ_PERMISSION),
				Map.entry("MenuController.permissionOptions", MenuPermissions.READ_PERMISSION),
				Map.entry("MenuController.create", MenuPermissions.CREATE_PERMISSION),
				Map.entry("MenuController.update", MenuPermissions.UPDATE_PERMISSION),
				Map.entry("MenuController.delete", MenuPermissions.DELETE_PERMISSION),
				Map.entry("OperationTypeController.list", OperationTypePermissions.READ_PERMISSION),
				Map.entry("OperationTypeController.options", MenuPermissions.READ_PERMISSION),
				Map.entry("OperationTypeController.create", OperationTypePermissions.CREATE_PERMISSION),
				Map.entry("OperationTypeController.update", OperationTypePermissions.UPDATE_PERMISSION),
				Map.entry("OperationTypeController.delete", OperationTypePermissions.DELETE_PERMISSION),
				Map.entry("PermissionController.list", RolePermissions.MANAGE_PERMISSION),
				Map.entry("RoleController.list", RolePermissions.READ_PERMISSION),
				Map.entry("RoleController.create", RolePermissions.CREATE_PERMISSION),
				Map.entry("RoleController.update", RolePermissions.UPDATE_PERMISSION),
				Map.entry("RoleController.delete", RolePermissions.DELETE_PERMISSION),
				Map.entry("RoleDataScopeController.get", RolePermissions.MANAGE_PERMISSION),
				Map.entry("RoleDataScopeController.save", RolePermissions.MANAGE_PERMISSION),
				Map.entry("RoleMemberController.list", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("RoleMemberController.assign", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("RoleMemberController.revoke", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("RolePermissionController.list", RolePermissions.MANAGE_PERMISSION),
				Map.entry("RolePermissionController.replace", RolePermissions.MANAGE_PERMISSION),
				Map.entry("RolePermissionController.grant", RolePermissions.MANAGE_PERMISSION),
				Map.entry("RolePermissionController.revoke", RolePermissions.MANAGE_PERMISSION),
				Map.entry("RolePermissionController.change", RolePermissions.MANAGE_PERMISSION));
		var types = List.of(io.ontoaxis.system.controller.IdentityDirectoryController.class,
				io.ontoaxis.system.controller.IdentityPlatformController.class,
				io.ontoaxis.system.controller.MenuAuthorizationController.class,
				io.ontoaxis.system.controller.MenuController.class,
				io.ontoaxis.system.controller.OperationTypeController.class,
				io.ontoaxis.system.controller.PermissionController.class,
				io.ontoaxis.system.controller.RoleController.class,
				io.ontoaxis.system.controller.RoleDataScopeController.class,
				io.ontoaxis.system.controller.RoleMemberController.class,
				io.ontoaxis.system.controller.RolePermissionController.class);
		java.util.Set<String> checked = new java.util.HashSet<>();
		for (Class<?> type : types)
			for (var method : type.getDeclaredMethods()) {
				if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class))
					continue;
				String key = type.getSimpleName() + "." + method.getName();
				var permission = method.getAnnotation(RequiresPermission.class);
				assertThat(permission).as(key).isNotNull();
				assertThat(permission.value()).as(key).isEqualTo(expected.get(key));
				assertThat(Modifier.isFinal(method.getModifiers())).as(key).isFalse();
				checked.add(key);
				for (var parameter : method.getParameters())
					if (parameter.isAnnotationPresent(org.springframework.web.bind.annotation.RequestBody.class)) {
						assertThat(parameter.getType().isRecord()).as(key + " body").isTrue();
						assertThat(java.util.Arrays.stream(parameter.getType().getRecordComponents())
							.map(java.lang.reflect.RecordComponent::getName))
							.doesNotContain("actor", "metadata", "expectedTargetVersion");
					}
			}
		assertThat(checked).containsExactlyInAnyOrderElementsOf(expected.keySet());
	}

	/** 业务Service不持有入口权限注解，普通业务读取不需要SecurityContext。 */
	@Test
	void businessServicesRemainIndependentOfCallerSecurityContext() {
		for (Class<?> type : List.of(DefaultRoleManagementService.class, DefaultRolePermissionService.class,
				DefaultRoleMemberService.class, DefaultIdentityDirectoryService.class, DefaultMenuService.class))
			for (var method : type.getDeclaredMethods())
				assertThat(method.getAnnotation(RequiresPermission.class)).as(type.getName() + "." + method.getName())
					.isNull();
		SecurityContextHolder.clearContext();
		var repository = mock(io.ontoaxis.system.repository.IdentityMappingRepository.class);
		when(repository.findIdentities("", 1, 20)).thenReturn(new AccessPage<>(List.of(), 0));
		assertThat(new DefaultIdentityDirectoryService(repository, false).findIdentities("", 1, 20).items()).isEmpty();
		assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
	}

	/** 策略与目标与请求不一致须拒绝且不留下上下文。 */
	@Test
	void rejectsMismatchedResourceBeforeEntryBody() {
		this.contexts.run(context -> {
			var controller = context.getBean(TargetController.class);
			assertThatThrownBy(() -> controller.mismatched("mismatch-target")).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("目标与请求不一致");
			assertThat(controller.calls()).isZero();
			assertThatThrownBy(context.getBean(CheckedEntryContext.class)::current).hasMessageContaining("缺少入口检查上下文");
		});
	}

	/** 通用权限拦截不替业务决定是否需要版本。 */
	@Test
	void leavesVersionRequirementsToBusinessUseCase() {
		this.contexts.run(context -> {
			var controller = context.getBean(TargetController.class);
			controller.missingVersion("no-version");
			assertThat(controller.calls()).isEqualTo(1);
			assertThatThrownBy(context.getBean(CheckedEntryContext.class)::current).hasMessageContaining("缺少入口");
		});
	}

	/** 嵌套入口的异常恢复外层目标，最外层退出后移除可信上下文。 */
	@Test
	void restoresNestedContextAndClearsAfterException() {
		this.contexts.run(context -> {
			var controller = context.getBean(TargetController.class);
			assertThat(controller.outer("outer", controller).targetVersion()).isEqualTo(42L);
			assertThatThrownBy(context.getBean(CheckedEntryContext.class)::current)
				.isInstanceOf(IllegalStateException.class);
			assertThatThrownBy(() -> controller.fail("target")).isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(context.getBean(CheckedEntryContext.class)::current)
				.isInstanceOf(IllegalStateException.class);
		});
	}

	/** 注解仅保留必要参数，自动目标仍经过数据范围检查。 */
	@Test
	void supportsAutomaticProviderAndRejectsProviderWithoutTarget() {
		assertThat(RequiresPermission.class.getDeclaredMethods()).extracting(java.lang.reflect.Method::getName)
			.containsExactlyInAnyOrder("value", "label", "resourceId", "dataProvider");
		this.contexts.run(context -> {
			var controller = context.getBean(TargetController.class);
			assertThat(controller.automatic("target").targetId()).isEqualTo("target");
			assertThatThrownBy(() -> controller.automatic("outside")).isInstanceOfSatisfying(BusinessException.class,
					e -> assertThat(e.status()).isEqualTo(403));
			assertThatThrownBy(controller::providerWithoutTarget).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("缺少目标参数");
			assertThat(controller.calls()).isEqualTo(1);
			assertThatThrownBy(context.getBean(CheckedEntryContext.class)::current)
				.isInstanceOf(IllegalStateException.class);
		});
	}

	/**
	 * 提供受保护测试入口，返回调用计数以验证拒绝发生在业务执行之前。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class GuardedController {

		private int calls;

		private BusinessService businessService;

		public GuardedController(BusinessService businessService) {
			this.businessService = businessService;
		}

		/**
		 * @return 只读执行结果
		 */
		@RequiresPermission(value = PERMISSION, label = "查看菜单")
		public String read() {
			this.calls++;
			return "read";
		}

		/**
		 * @return 写执行结果
		 */
		@RequiresPermission(value = PERMISSION, label = "查看菜单")
		public String write() {
			assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
			this.calls++;
			return this.businessService.write();
		}

		/**
		 * @return 无持久化事务的授权测试入口结果
		 */
		@RequiresPermission(value = PERMISSION, label = "查看菜单")
		public String writeWithoutTransaction() {
			this.calls++;
			return "authorized";
		}

		/**
		 * @return 配置错误的入口结果
		 */
		@RequiresPermission(value = "invalid", label = "无效测试权限")
		public String invalid() {
			this.calls++;
			return "authorized";
		}

		/**
		 * @return 成功进入业务方法的次数
		 */
		public int calls() {
			return this.calls;
		}

	}

	/**
	 * 验证接口上的方法声明。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	interface InterfaceGuard {

		/**
		 * @return 受保护结果
		 */
		@RequiresPermission(value = PERMISSION, label = "查看菜单")
		String read();

	}

	/**
	 * 不重复接口注解的实现。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class InterfaceGuardService implements InterfaceGuard {

		@Override
		public String read() {
			return "authorized";
		}

	}

	/**
	 * 装配真实授权判断及受控持久化替身。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@Configuration(proxyBeanMethods = false)
	static class TestConfiguration {

		@Bean
		BusinessService businessService() {
			return new BusinessService();
		}

		@Bean
		TargetController targetController(CheckedEntryContext context) {
			return new TargetController(context);
		}

		/**
		 * @return 仅用于版本前置条件回归的可信个人范围
		 */
		@Bean
		io.ontoaxis.access.service.DataScopeService testDataScopeService() {
			return code -> new io.ontoaxis.platform.dto.ResolvedDataScopeDTO("https://idp.invalid", false,
					Set.of("user"), Set.of());
		}

		@Bean
		TestResourceDataProvider testResourceDataProvider() {
			return new TestResourceDataProvider();
		}

		/**
		 * @return 初始具备测试权限的仓储
		 */
		@Bean
		RolePermissionRepository rolePermissionRepository() {
			var repository = mock(RolePermissionRepository.class);
			when(repository.findEffectivePermissionCodes(any())).thenReturn(Set.of(PERMISSION));
			return repository;
		}

		/**
		 * 创建生产授权实现。
		 * @param repository 有效权限查询
		 * @return 生产授权能力
		 */
		@Bean
		AuthorizationService authorizationService(RolePermissionRepository repository) {
			var identityProvider = mock(OidcIdentityProvider.class);
			when(identityProvider.getCurrentIdentity())
				.thenReturn(new AuthenticatedIdentity("https://idp.invalid", "user", "user"));
			var catalog = mock(PermissionCatalogService.class);
			when(catalog.findDefinitions()).thenReturn(List.of(new PermissionDefinition(PERMISSION, "管理菜单", "system")));
			return new DefaultAuthorizationService(
					new io.ontoaxis.platform.security.authorization.AuthorizationDataProvider() {
						@Override
						public io.ontoaxis.platform.dto.AuthorizationSnapshotDTO loadAuthorization(
								AuthenticatedIdentity identity) {
							return new io.ontoaxis.platform.dto.AuthorizationSnapshotDTO(identity, Set.of(),
									repository.findEffectivePermissionCodes(identity), java.util.Map.of(),
									java.util.Map.of());
						}

					}, identityProvider);
		}

		/**
		 * @return 受保护入口
		 */
		@Bean
		GuardedController guardedService(BusinessService businessService) {
			return new GuardedController(businessService);
		}

		/**
		 * @return 接口声明入口
		 */
		@Bean
		InterfaceGuard interfaceGuard() {
			return new InterfaceGuardService();
		}

		/**
		 * @return 用于观察代理顺序的轻量事务管理器
		 */
		@Bean
		AbstractPlatformTransactionManager transactionManager() {
			return new TestTransactionManager();
		}

	}

	/**
	 * 提供不感知调用者身份的事务业务。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class BusinessService {

		@Transactional
		public String write() {
			assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
			return "written";
		}

	}

	/**
	 * 提供嵌套目标入口和错误策略入口。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class TargetController {

		private final CheckedEntryContext context;

		private int calls;

		public TargetController(CheckedEntryContext context) {
			this.context = context;
		}

		@RequiresPermission(value = PERMISSION, label = "查看菜单", dataProvider = "testResourceDataProvider",
				resourceId = "#id")
		public io.ontoaxis.platform.dto.CheckedEntryDTO outer(String id, TargetController nested) {
			var outer = this.context.currentFor(id);
			assertThatThrownBy(() -> nested.fail("inner")).isInstanceOf(IllegalArgumentException.class);
			assertThat(this.context.current()).isSameAs(outer);
			return outer;
		}

		@RequiresPermission(value = PERMISSION, label = "查看菜单", dataProvider = "testResourceDataProvider",
				resourceId = "#id")
		public void fail(String id) {
			this.calls++;
			assertThat(this.context.currentFor(id).targetId()).isEqualTo(id);
			throw new IllegalArgumentException("target body failed");
		}

		@RequiresPermission(value = PERMISSION, label = "查看菜单", dataProvider = "testResourceDataProvider",
				resourceId = "#id")
		public void mismatched(String id) {
			this.calls++;
		}

		/**
		 * @param id 测试目标
		 */
		@RequiresPermission(value = PERMISSION, label = "查看菜单", dataProvider = "testResourceDataProvider",
				resourceId = "#id")
		public void missingVersion(String id) {
			this.calls++;
		}

		/**
		 * @param id 测试记录标识 @return 已检查的目标
		 */
		@RequiresPermission(value = PERMISSION, label = "查看菜单", resourceId = "#id")
		public io.ontoaxis.platform.dto.CheckedEntryDTO automatic(String id) {
			this.calls++;
			return this.context.currentFor(id);
		}

		/** 无目标却配置提供者，必须明确拒绝。 */
		@RequiresPermission(value = PERMISSION, label = "查看菜单", dataProvider = "testResourceDataProvider")
		public void providerWithoutTarget() {
			this.calls++;
		}

		public int calls() {
			return this.calls;
		}

	}

	/**
	 * 只提供测试资源版本，不替代权限判断。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class TestResourceDataProvider implements PermissionResourceDataProvider {

		@Override
		public Set<String> resourceTypes() {
			return Set.of("system:menu");
		}

		@Override
		public PermissionResourceDTO getResource(String resourceId) {
			return new PermissionResourceDTO(resourceId.equals("mismatch-target") ? "other" : resourceId,
					resourceId.equals("no-version") ? null : 42L, "https://idp.invalid",
					resourceId.equals("outside") ? "other" : "user", null, false, Set.of());
		}

	}

	/**
	 * 仅驱动 Spring 事务同步状态，不模拟数据库持久化。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class TestTransactionManager extends AbstractPlatformTransactionManager {

		@Override
		protected Object doGetTransaction() {
			return new Object();
		}

		@Override
		protected boolean isExistingTransaction(Object transaction) {
			return TransactionSynchronizationManager.isActualTransactionActive();
		}

		@Override
		protected void doBegin(Object transaction, TransactionDefinition definition) {
		}

		@Override
		protected void doCommit(DefaultTransactionStatus status) {
		}

		@Override
		protected void doRollback(DefaultTransactionStatus status) {
		}

	}

}
