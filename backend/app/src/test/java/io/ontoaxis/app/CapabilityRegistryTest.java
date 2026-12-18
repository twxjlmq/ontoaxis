package io.ontoaxis.app;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import io.ontoaxis.core.capability.CapabilityRegistry;
import io.ontoaxis.web.capability.PermissionAnnotationScanner;
import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.web.config.CapabilityConfiguration;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import org.junit.jupiter.api.Test;

import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.framework.autoproxy.AutoProxyUtils;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证实际 HTTP 注解收集、代理类型及不可变目录的一致性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class CapabilityRegistryTest {

	/** 同一权限可用于多个入口，返回目录不可修改。 */
	@Test
	void mergesIdenticalPermissionsAndPublishesImmutableDirectory() {
		var definition = new PermissionDefinition("system:menu:read", "查看菜单", "system");
		var registry = new CapabilityRegistry(List.of(definition, definition));
		assertThat(registry.permissions()).containsExactly(definition);
		assertThatThrownBy(() -> registry.permissions().clear()).isInstanceOf(UnsupportedOperationException.class);
	}

	/** 相同编码的名称不能互相覆盖。 */
	@Test
	void rejectsConflictingNames() {
		assertThatThrownBy(
				() -> new CapabilityRegistry(List.of(new PermissionDefinition("system:menu:read", "查看菜单", "system"),
						new PermissionDefinition("system:menu:read", "其他名称", "system"))))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("不同名称");
	}

	/** 仅收集已装配 Controller 的映射方法，忽略普通 helper。 */
	@Test
	void collectsMappedControllerMethodsAfterSingletonInitialization() {
		new ApplicationContextRunner().withUserConfiguration(CapabilityConfiguration.class, TestController.class)
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context.getBean(CapabilityRegistry.class).permissions())
					.containsExactly(new PermissionDefinition("test:resource:read", "查看资源", "test"));
			});
	}

	/** 扫描不会为了读取元数据创建懒加载控制器。 */
	@Test
	void doesNotInstantiateControllersAndRejectsPrematureReads() {
		var factory = new DefaultListableBeanFactory();
		var creations = new AtomicInteger();
		var definition = new RootBeanDefinition(TestController.class, () -> {
			creations.incrementAndGet();
			return new TestController();
		});
		definition.setLazyInit(true);
		factory.registerBeanDefinition("controller", definition);
		var registry = new CapabilityRegistry(new PermissionAnnotationScanner(factory)::scan);
		assertThatThrownBy(registry::permissions).isInstanceOf(IllegalStateException.class);
		registry.afterSingletonsInstantiated();
		assertThat(registry.permissions()).hasSize(1);
		assertThat(creations).hasValue(0);
	}

	/** JDK 代理保留原始类型元数据，接口映射仍可读取。 */
	@Test
	void readsInterfaceAnnotationsFromJdkProxyTargetMetadata() {
		var factory = new DefaultListableBeanFactory();
		var proxy = new ProxyFactory(new InterfaceController());
		proxy.setInterfaces(ReadEndpoint.class);
		var definition = new RootBeanDefinition(ReadEndpoint.class, () -> (ReadEndpoint) proxy.getProxy());
		definition.setAttribute(AutoProxyUtils.ORIGINAL_TARGET_CLASS_ATTRIBUTE, InterfaceController.class);
		factory.registerBeanDefinition("controller", definition);
		var registry = new CapabilityRegistry(new PermissionAnnotationScanner(factory)::scan);
		registry.afterSingletonsInstantiated();
		assertThat(registry.permissions())
			.containsExactly(new PermissionDefinition("test:interface:read", "查看接口资源", "test"));
	}

	/** 附加依赖本身不能触发方法拦截，缺失主权限时必须在启动阶段拒绝。 */
	@Test
	void rejectsDependenciesWithoutPrimaryPermission() {
		var factory = new DefaultListableBeanFactory();
		factory.registerBeanDefinition("controller", new RootBeanDefinition(MissingPrimaryController.class));
		assertThatThrownBy(new PermissionAnnotationScanner(factory)::scan).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("主权限");
	}

	/**
	 * 模拟仅声明依赖而遗漏主权限的错误配置。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@RestController
	static class MissingPrimaryController {

		@GetMapping("/test/missing-primary")
		@PermissionDependencies("test:resource:read")
		public void read() {
		}

	}

	/** 无效名称必须在启动时失败，不能发布半份目录。 */
	@Test
	void rejectsInvalidLabelDuringStartup() {
		new ApplicationContextRunner().withUserConfiguration(CapabilityConfiguration.class, InvalidController.class)
			.run(context -> assertThat(context).hasFailed());
	}

	/**
	 * 实际映射与非映射方法的测试入口。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@RestController
	static class TestController {

		/** 查看测试资源。 */
		@GetMapping("/test/resource")
		@RequiresPermission(value = "test:resource:read", label = "查看资源")
		public void read() {
		}

		/** 普通辅助方法不进入 HTTP 目录。 */
		@RequiresPermission(value = "test:helper:read", label = "辅助方法")
		public void helper() {
		}

	}

	/**
	 * 接口映射契约。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	interface ReadEndpoint {

		/** 查看接口资源。 */
		@GetMapping("/test/interface")
		@RequiresPermission(value = "test:interface:read", label = "查看接口资源")
		void read();

	}

	/**
	 * 接口映射实现。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@RestController
	static class InterfaceController implements ReadEndpoint {

		@Override
		public void read() {
		}

	}

	/**
	 * 名称为空的非法入口。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@RestController
	static class InvalidController {

		/** 验证启动失败。 */
		@GetMapping("/test/invalid")
		@RequiresPermission(value = "test:invalid:read", label = " ")
		public void read() {
		}

	}

}
