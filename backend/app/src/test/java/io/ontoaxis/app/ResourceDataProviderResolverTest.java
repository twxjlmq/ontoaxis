package io.ontoaxis.app;

import java.util.Set;

import io.ontoaxis.access.security.permission.ResourceDataProviderResolver;
import io.ontoaxis.platform.dto.PermissionResourceDTO;
import io.ontoaxis.platform.security.authorization.PermissionResourceDataProvider;
import org.junit.jupiter.api.Test;

import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.BeanNotOfRequiredTypeException;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证资源来源的显式优先、唯一自动匹配和代理兼容，错误配置不能降级放行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ResourceDataProviderResolverTest {

	@Test
	void matchesResourcePrefixAcrossOperationsWithoutLoadingResource() {
		var beans = new DefaultListableBeanFactory();
		var provider = new TestProvider();
		beans.registerSingleton("datasetFacts", provider);
		var resolver = new ResourceDataProviderResolver(beans);
		assertThat(resolver.resolve("dataset:dataset:delete", "")).isSameAs(provider);
		assertThat(resolver.resolve("dataset:dataset:update", "")).isSameAs(provider);
		assertThat(provider.reads).isZero();
	}

	@Test
	void explicitProviderWinsEvenWhenAutomaticMatchIsAmbiguous() {
		var beans = new DefaultListableBeanFactory();
		var provider = new TestProvider();
		beans.registerSingleton("first", provider);
		beans.registerSingleton("second", new TestProvider());
		PermissionResourceDataProvider explicit = id -> null;
		beans.registerSingleton("explicit", explicit);
		var resolver = new ResourceDataProviderResolver(beans);
		assertThat(resolver.resolve("dataset:dataset:delete", "explicit")).isSameAs(explicit);
		assertThatThrownBy(() -> resolver.resolve("dataset:dataset:delete", ""))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("唯一匹配");
	}

	@Test
	void rejectsMissingOrWrongExplicitBeanWithoutAutomaticFallback() {
		var beans = new DefaultListableBeanFactory();
		beans.registerSingleton("validAutomatic", new TestProvider());
		beans.registerSingleton("wrong", "not a provider");
		var resolver = new ResourceDataProviderResolver(beans);
		assertThatThrownBy(() -> resolver.resolve("dataset:dataset:delete", "missing"))
			.isInstanceOf(NoSuchBeanDefinitionException.class);
		assertThatThrownBy(() -> resolver.resolve("dataset:dataset:delete", "wrong"))
			.isInstanceOf(BeanNotOfRequiredTypeException.class);
	}

	@Test
	void rejectsMissingAutomaticMatchAndMalformedCodes() {
		var beans = new DefaultListableBeanFactory();
		beans.registerSingleton("explicitOnly", (PermissionResourceDataProvider) id -> null);
		var resolver = new ResourceDataProviderResolver(beans);
		assertThatThrownBy(() -> resolver.resolve("dataset:dataset:delete", ""))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("唯一匹配");
		assertThatThrownBy(() -> resolver.resolve("dataset:dataset", "")).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("编码不合法");
	}

	@Test
	void matchesPublicInterfaceMetadataThroughJdkAndClassProxies() {
		for (boolean classProxy : new boolean[] { false, true }) {
			var factory = new ProxyFactory(new TestProvider());
			factory.setProxyTargetClass(classProxy);
			var proxy = factory.getProxy();
			var beans = new DefaultListableBeanFactory();
			beans.registerSingleton("proxiedFacts", proxy);
			assertThat(new ResourceDataProviderResolver(beans).resolve("dataset:dataset:delete", "")).isSameAs(proxy);
		}
	}

	/**
	 * 暴露自动资源标识，计数用于证明匹配阶段不会读取业务记录。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class TestProvider implements PermissionResourceDataProvider {

		private int reads;

		@Override
		public Set<String> resourceTypes() {
			return Set.of("dataset:dataset");
		}

		@Override
		public PermissionResourceDTO getResource(String resourceId) {
			this.reads++;
			return new PermissionResourceDTO(resourceId, null, "issuer", "owner", null, false, Set.of());
		}

	}

}
