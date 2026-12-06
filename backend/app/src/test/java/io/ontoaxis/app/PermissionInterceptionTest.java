package io.ontoaxis.app;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Set;

import io.ontoaxis.access.repository.AuthorizationWriteLock;
import io.ontoaxis.access.repository.RolePermissionRepository;
import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.access.service.impl.DefaultAuthorizationService;
import io.ontoaxis.access.service.impl.DefaultIdentityDirectoryService;
import io.ontoaxis.access.service.impl.DefaultRoleManagementService;
import io.ontoaxis.access.service.impl.DefaultRoleMemberService;
import io.ontoaxis.access.service.impl.DefaultRolePermissionService;
import io.ontoaxis.access.service.support.OidcIdentityProvider;
import io.ontoaxis.access.service.support.PermissionCatalogService;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.config.PermissionInterceptionConfiguration;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.permission.PermissionAdvisor;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.service.DefaultMenuService;
import org.junit.jupiter.api.Test;

import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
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

	private static final String PERMISSION = "system:menu:manage";

	private final ApplicationContextRunner contexts = new ApplicationContextRunner()
		.withUserConfiguration(PermissionInterceptionConfiguration.class, TestConfiguration.class);

	/** 检查写锁早于权限查询，且二者与业务方法均处于事务内。 */
	@Test
	void checksWritePermissionInsideTransactionBeforeTarget() {
		this.contexts.run(context -> {
			var lock = context.getBean(AuthorizationWriteLock.class);
			var repository = context.getBean(RolePermissionRepository.class);
			doAnswer(invocation -> {
				assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
				return null;
			}).when(lock).acquireAuthorizationWriteLock();
			assertThat(context.getBean(GuardedService.class).write()).isEqualTo("written");
			var order = inOrder(lock, repository);
			order.verify(lock).acquireAuthorizationWriteLock();
			order.verify(repository).findEffectivePermissionCodes(any());
			assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
		});
	}

	/** 同一代理每次重新查询授权，撤权后目标方法不能执行。 */
	@Test
	void rechecksRevokedPermissionAndRejectsBeforeBody() {
		this.contexts.run(context -> {
			var service = context.getBean(GuardedService.class);
			assertThat(service.read()).isEqualTo("read");
			when(context.getBean(RolePermissionRepository.class).findEffectivePermissionCodes(any()))
				.thenReturn(Set.of());
			assertThatThrownBy(service::read).isInstanceOf(BusinessException.class).hasMessageContaining("没有操作权限");
			assertThatThrownBy(service::write).isInstanceOf(BusinessException.class);
			assertThat(service.calls()).isEqualTo(1);
			assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
		});
	}

	/** 写入口漏加事务时拒绝执行，不因注解存在而放行。 */
	@Test
	void rejectsWriteWithoutTransaction() {
		this.contexts.run(context -> {
			var service = context.getBean(GuardedService.class);
			assertThatThrownBy(service::writeWithoutTransaction).hasMessageContaining("需要已有事务");
			assertThat(service.calls()).isZero();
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
			.withBean(GuardedService.class)
			.run(context -> assertThatThrownBy(context.getBean(GuardedService.class)::read)
				.isInstanceOf(NoSuchBeanDefinitionException.class));
	}

	/** 越权编码不能以错误配置绕过权限解析。 */
	@Test
	void rejectsMalformedPermissionDeclaration() {
		this.contexts.run(context -> {
			var service = context.getBean(GuardedService.class);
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

	/** 管理服务新增公开方法时必须明确声明权限，可信观察和本人导航单独豁免。 */
	@Test
	void coversEveryPublicManagementEntry() {
		var types = List.of(DefaultRoleManagementService.class, DefaultRolePermissionService.class,
				DefaultRoleMemberService.class, DefaultIdentityDirectoryService.class, DefaultMenuService.class);
		for (Class<?> type : types) {
			assertThat(Modifier.isFinal(type.getModifiers())).isFalse();
			for (var method : type.getDeclaredMethods()) {
				if (!Modifier.isPublic(method.getModifiers())
						|| (type == DefaultIdentityDirectoryService.class && method.getName().equals("observe"))
						|| (type == DefaultMenuService.class && method.getName().equals("navigation"))) {
					continue;
				}
				var permission = method.getAnnotation(RequiresPermission.class);
				assertThat(permission).as("%s.%s", type.getSimpleName(), method.getName()).isNotNull();
				assertThat(Modifier.isFinal(method.getModifiers())).isFalse();
				assertThat(permission.write()).isEqualTo(method.isAnnotationPresent(Transactional.class));
			}
		}
	}

	/**
	 * 提供受保护测试入口，返回调用计数以验证拒绝发生在业务执行之前。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class GuardedService {

		private int calls;

		/**
		 * @return 只读执行结果
		 */
		@RequiresPermission(PERMISSION)
		public String read() {
			this.calls++;
			return "read";
		}

		/**
		 * @return 写执行结果
		 */
		@Transactional
		@RequiresPermission(value = PERMISSION, write = true)
		public String write() {
			assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
			this.calls++;
			return "written";
		}

		/**
		 * @return 缺失事务的错误入口结果
		 */
		@RequiresPermission(value = PERMISSION, write = true)
		public String writeWithoutTransaction() {
			this.calls++;
			return "unsafe";
		}

		/**
		 * @return 配置错误的入口结果
		 */
		@RequiresPermission("invalid")
		public String invalid() {
			this.calls++;
			return "unsafe";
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
		@RequiresPermission(PERMISSION)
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
			return "unsafe";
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
		 * @return 授权写锁替身
		 */
		@Bean
		AuthorizationWriteLock authorizationWriteLock() {
			return mock(AuthorizationWriteLock.class);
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
		 * @param lock 授权写锁
		 * @return 生产授权能力
		 */
		@Bean
		AuthorizationService authorizationService(RolePermissionRepository repository, AuthorizationWriteLock lock) {
			var identityProvider = mock(OidcIdentityProvider.class);
			when(identityProvider.getCurrentIdentity())
				.thenReturn(new AuthenticatedIdentity("https://idp.invalid", "user", "user"));
			var catalog = mock(PermissionCatalogService.class);
			when(catalog.findDefinitions()).thenReturn(List.of(new PermissionDefinition(PERMISSION, "管理菜单", "system")));
			return new DefaultAuthorizationService(repository, identityProvider, catalog, lock);
		}

		/**
		 * @return 受保护入口
		 */
		@Bean
		GuardedService guardedService() {
			return new GuardedService();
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
