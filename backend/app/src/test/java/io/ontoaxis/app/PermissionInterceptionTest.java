package io.ontoaxis.app;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.access.config.PermissionInterceptionConfiguration;
import io.ontoaxis.access.service.impl.DefaultAuthorizationService;
import io.ontoaxis.access.service.impl.OidcIdentityProvider;
import io.ontoaxis.basic.capability.DictionaryPermissions;
import io.ontoaxis.basic.capability.MenuPermissions;
import io.ontoaxis.basic.capability.OperationTypePermissions;
import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.capability.SystemParameterPermissions;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.service.impl.DefaultIdentityDirectoryService;
import io.ontoaxis.basic.service.impl.DefaultMenuService;
import io.ontoaxis.basic.service.impl.DefaultRoleManagementService;
import io.ontoaxis.basic.service.impl.DefaultRoleMemberService;
import io.ontoaxis.basic.service.impl.DefaultRolePermissionService;
import io.ontoaxis.core.dto.AuthorizationMetadataDTO;
import io.ontoaxis.core.dto.PermissionResourceDTO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.authorization.PermissionResourceDataProvider;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.permission.RequiresPermission;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.aop.Advisor;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.authorization.AuthorizationDeniedException;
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

	private static final String TARGET_UUID = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";

	private final ApplicationContextRunner contexts = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(TransactionAutoConfiguration.class))
		.withUserConfiguration(PermissionInterceptionConfiguration.class, TestConfiguration.class);

	/** 每个入口测试均提供由 Spring Security 持有的认证主体，授权能力替身不替代认证。 */
	@BeforeEach
	void authenticateTestUser() {
		SecurityContextHolder.getContext()
			.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
					"user", "",
					List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("OIDC_USER"))));
	}

	/** 清除测试线程的认证主体，避免跨用例复用登录状态。 */
	@AfterEach
	void clearAuthentication() {
		SecurityContextHolder.clearContext();
	}

	/**
	 * 仅允许复用同一目标的授权元数据，兼容大小写不同的 UUID。
	 */
	@Test
	void requiresMatchingAuthorizationTarget() {
		String id = TARGET_UUID;
		var metadata = new AuthorizationMetadataDTO(BusinessWriteFixtures.metadata().actor(), id, 7L, true);
		AuthorizationMetadataContext context = () -> metadata;
		assertThat(context.requireMatchingTarget(id)).isSameAs(metadata);
		AuthorizationMetadataContext named = () -> new AuthorizationMetadataDTO(metadata.actor(), "Menu", 7L, false);
		assertThatThrownBy(() -> named.requireMatchingTarget("menu")).isInstanceOf(IllegalStateException.class);
		assertThat(context.requireMatchingTarget(id.toUpperCase(java.util.Locale.ROOT))).isSameAs(metadata);
		assertThatThrownBy(() -> context.requireMatchingTarget("other")).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> context.requireMatchingTarget(null)).isInstanceOf(IllegalStateException.class);
		AuthorizationMetadataContext untargeted = BusinessWriteFixtures.bindingContext()::requireCurrent;
		assertThat(untargeted.requireMatchingTarget(null).targetId()).isNull();
		assertThatThrownBy(() -> untargeted.requireMatchingTarget(id)).isInstanceOf(IllegalStateException.class);
	}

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
			assertThatThrownBy(service::read).isInstanceOf(AuthorizationDeniedException.class);
			assertThatThrownBy(service::write).isInstanceOf(AuthorizationDeniedException.class);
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
			assertThatThrownBy(context.getBean(InterfaceGuard.class)::read)
				.isInstanceOf(AuthorizationDeniedException.class);
		});
	}

	/** 缺失授权实现时不能用空实现或缺省权限放行。 */
	@Test
	void rejectsMissingEvaluator() {
		new ApplicationContextRunner().withUserConfiguration(PermissionInterceptionConfiguration.class)
			.withBean(BusinessService.class)
			.withBean(GuardedController.class)
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.hasRootCauseInstanceOf(org.springframework.beans.factory.NoSuchBeanDefinitionException.class)
				.hasStackTraceContaining("PermissionEvaluator"));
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
			factory.addAdvisor(context.getBean("requiresPermissionInterceptor", Advisor.class));
			factory.addAdvisor(context.getBean("authorizationContextAdvisor", Advisor.class));
			var service = (InterfaceGuard) factory.getProxy();
			assertThatThrownBy(service::read).isInstanceOf(AuthorizationDeniedException.class);
		});
	}

	/** 未认证与匿名主体不能靠授权数据替身绕过 Spring Security 的认证要求。 */
	@Test
	void rejectsMissingAndAnonymousAuthenticationBeforeEntryBody() {
		this.contexts.run(context -> {
			var controller = context.getBean(GuardedController.class);
			SecurityContextHolder.clearContext();
			assertThatThrownBy(controller::read).isInstanceOf(
					org.springframework.security.authentication.AuthenticationCredentialsNotFoundException.class);
			SecurityContextHolder.getContext()
				.setAuthentication(new org.springframework.security.authentication.AnonymousAuthenticationToken("test",
						"anonymous", List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(
								"ROLE_ANONYMOUS"))));
			assertThatThrownBy(controller::read).isInstanceOf(
					org.springframework.security.authentication.AuthenticationCredentialsNotFoundException.class);
			assertThat(controller.calls()).isZero();
			assertThatThrownBy(context.getBean(AuthorizationMetadataContext.class)::requireCurrent)
				.hasMessageContaining("缺少入口");
		});
	}

	/** 由原生拦截器执行拒绝并发布标准安全事件，拒绝后不建立入口上下文。 */
	@Test
	void usesNativeInterceptorAndPublishesSpringAuthorizationDeniedEvent() {
		this.contexts.run(context -> {
			assertThat(context.getBean("requiresPermissionInterceptor")).isInstanceOf(
					org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor.class);
			when(context.getBean(RolePermissionRepository.class).findEffectivePermissionCodes(any()))
				.thenReturn(Set.of());
			assertThatThrownBy(context.getBean(GuardedController.class)::read)
				.isInstanceOf(AuthorizationDeniedException.class);
			assertThat(context.getBean(DeniedEventRecorder.class).events).hasSize(1);
			assertThatThrownBy(context.getBean(AuthorizationMetadataContext.class)::requireCurrent)
				.hasMessageContaining("缺少入口");
		});
	}

	/** 所有真实管理HTTP入口声明精确功能权限和目标参数。 */
	@Test
	void coversEveryPublicManagementEntry() {
		Map<String, String> expected = Map.ofEntries(
				Map.entry("IdentityDirectoryController.list", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("AuditLogController.operation", "system:operation-log:read"),
				Map.entry("AuditLogController.login", "system:login-log:read"),
				Map.entry("AuditLogController.security", "system:security-log:read"),
				Map.entry("DirectoryController.detail", "system:directory:read"),
				Map.entry("DirectoryController.changeAccess", "system:directory:update"),
				Map.entry("IdentityPlatformController.directoryUsers", "system:directory:read"),
				Map.entry("IdentityPlatformController.directoryDepartments", "system:directory:read"),
				Map.entry("RoleGroupController.list", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("RoleGroupController.bind", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("RoleGroupController.unbind", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("IdentityPlatformController.users", RolePermissions.MANAGE_PERMISSION),
				Map.entry("IdentityPlatformController.memberUsers", RolePermissions.MEMBERS_PERMISSION),
				Map.entry("IdentityPlatformController.memberDepartments", RolePermissions.MEMBERS_PERMISSION),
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
				Map.entry("DictionaryController.list", DictionaryPermissions.READ),
				Map.entry("DictionaryController.getItemLimit", DictionaryPermissions.READ),
				Map.entry("DictionaryController.options", DictionaryPermissions.READ),
				Map.entry("DictionaryController.releases", DictionaryPermissions.READ),
				Map.entry("DictionaryController.create", DictionaryPermissions.CREATE),
				Map.entry("DictionaryController.update", DictionaryPermissions.UPDATE),
				Map.entry("DictionaryController.delete", DictionaryPermissions.DELETE),
				Map.entry("DictionaryController.publish", DictionaryPermissions.PUBLISH),
				Map.entry("SystemParameterController.list", SystemParameterPermissions.READ),
				Map.entry("SystemParameterController.update", SystemParameterPermissions.UPDATE),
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
		var types = List.of(io.ontoaxis.basic.controller.IdentityDirectoryController.class,
				io.ontoaxis.basic.controller.IdentityPlatformController.class,
				io.ontoaxis.basic.controller.DirectoryController.class,
				io.ontoaxis.basic.controller.AuditLogController.class,
				io.ontoaxis.basic.controller.RoleGroupController.class,
				io.ontoaxis.basic.controller.MenuAuthorizationController.class,
				io.ontoaxis.basic.controller.MenuController.class,
				io.ontoaxis.basic.controller.OperationTypeController.class,
				io.ontoaxis.basic.controller.DictionaryController.class,
				io.ontoaxis.basic.controller.SystemParameterController.class,
				io.ontoaxis.basic.controller.PermissionController.class,
				io.ontoaxis.basic.controller.RoleController.class,
				io.ontoaxis.basic.controller.RoleDataScopeController.class,
				io.ontoaxis.basic.controller.RoleMemberController.class,
				io.ontoaxis.basic.controller.RolePermissionController.class);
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
		var repository = mock(IdentityMappingRepository.class);
		var directory = mock(IdentityPlatformDirectory.class);
		when(directory.findUsers("", 1, 20)).thenReturn(new AccessPage<>(List.of(), 0));
		assertThat(new DefaultIdentityDirectoryService(Optional.of(repository), directory).findIdentities("", 1, 20)
			.items()).isEmpty();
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
			assertThatThrownBy(context.getBean(AuthorizationMetadataContext.class)::requireCurrent)
				.hasMessageContaining("缺少入口授权上下文");
		});
	}

	/** 通用权限拦截不替业务决定是否需要版本。 */
	@Test
	void leavesVersionRequirementsToBusinessUseCase() {
		this.contexts.run(context -> {
			var controller = context.getBean(TargetController.class);
			controller.missingVersion("no-version");
			assertThat(controller.calls()).isEqualTo(1);
			assertThatThrownBy(context.getBean(AuthorizationMetadataContext.class)::requireCurrent)
				.hasMessageContaining("缺少入口");
		});
	}

	/** 嵌套入口的异常恢复外层目标，最外层退出后移除可信上下文。 */
	@Test
	void restoresNestedContextAndClearsAfterException() {
		this.contexts.run(context -> {
			var controller = context.getBean(TargetController.class);
			assertThat(controller.outer("outer", controller).targetVersion()).isEqualTo(42L);
			assertThatThrownBy(context.getBean(AuthorizationMetadataContext.class)::requireCurrent)
				.isInstanceOf(IllegalStateException.class);
			assertThatThrownBy(() -> controller.fail("target")).isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(context.getBean(AuthorizationMetadataContext.class)::requireCurrent)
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
			assertThat(controller.automatic(TARGET_UUID.toUpperCase(java.util.Locale.ROOT)).targetId())
				.isEqualTo(TARGET_UUID);
			assertThatThrownBy(() -> controller.automatic("outside")).isInstanceOf(AuthorizationDeniedException.class);
			assertThatThrownBy(controller::providerWithoutTarget).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("缺少目标参数");
			assertThat(controller.calls()).isEqualTo(2);
			assertThatThrownBy(context.getBean(AuthorizationMetadataContext.class)::requireCurrent)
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
	 * 收集框架发布的拒绝事件，不从业务异常猜测授权是否执行。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class DeniedEventRecorder implements
			org.springframework.context.ApplicationListener<org.springframework.security.authorization.event.AuthorizationDeniedEvent<?>> {

		private final java.util.List<org.springframework.security.authorization.event.AuthorizationDeniedEvent<?>> events = new java.util.ArrayList<>();

		@Override
		public void onApplicationEvent(
				org.springframework.security.authorization.event.AuthorizationDeniedEvent<?> event) {
			this.events.add(event);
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

		/**
		 * @return 框架授权拒绝事件观察器
		 */
		@Bean
		DeniedEventRecorder deniedEventRecorder() {
			return new DeniedEventRecorder();
		}

		@Bean
		BusinessService businessService() {
			return new BusinessService();
		}

		@Bean
		TargetController targetController(AuthorizationMetadataContext context) {
			return new TargetController(context);
		}

		/**
		 * @return 仅用于版本前置条件回归的可信个人范围
		 */
		@Bean
		io.ontoaxis.access.service.DataScopeService testDataScopeService() {
			return code -> new io.ontoaxis.core.dto.ResolvedDataScopeDTO("https://idp.invalid", false, Set.of("user"),
					Set.of());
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
			return new DefaultAuthorizationService(
					new io.ontoaxis.core.security.authorization.AuthorizationDataProvider() {
						@Override
						public io.ontoaxis.core.dto.EffectiveAuthorizationDTO loadAuthorization(
								AuthenticatedIdentity identity) {
							return new io.ontoaxis.core.dto.EffectiveAuthorizationDTO(identity, Set.of(),
									repository.findEffectivePermissionCodes(Set.of()), java.util.Map.of(),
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

		private final AuthorizationMetadataContext context;

		private int calls;

		public TargetController(AuthorizationMetadataContext context) {
			this.context = context;
		}

		@RequiresPermission(value = PERMISSION, label = "查看菜单", dataProvider = "testResourceDataProvider",
				resourceId = "#id")
		public AuthorizationMetadataDTO outer(String id, TargetController nested) {
			var outer = this.context.requireMatchingTarget(id);
			assertThatThrownBy(() -> nested.fail("inner")).isInstanceOf(IllegalArgumentException.class);
			assertThat(this.context.requireCurrent()).isSameAs(outer);
			return outer;
		}

		@RequiresPermission(value = PERMISSION, label = "查看菜单", dataProvider = "testResourceDataProvider",
				resourceId = "#id")
		public void fail(String id) {
			this.calls++;
			assertThat(this.context.requireMatchingTarget(id).targetId()).isEqualTo(id);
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
		public AuthorizationMetadataDTO automatic(String id) {
			this.calls++;
			return this.context.requireMatchingTarget(id);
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
			String id = TARGET_UUID.equalsIgnoreCase(resourceId) ? TARGET_UUID : resourceId;
			return new PermissionResourceDTO(resourceId.equals("mismatch-target") ? "other" : id,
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
