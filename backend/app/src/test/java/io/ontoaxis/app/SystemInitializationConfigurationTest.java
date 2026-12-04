package io.ontoaxis.app;

import io.ontoaxis.access.config.AccessConfiguration;
import io.ontoaxis.system.config.SystemInitializationConfiguration;
import io.ontoaxis.system.config.SystemInitializationProperties;
import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;

/**
 * 验证初始化配置失败时不启用内存授权，并保持免数据库调试兼容。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
class SystemInitializationConfigurationTest {

	/** 开启引导但未指定用户名属于明确的配置错误。 */
	@Test
	void requiresExplicitAdministratorUsername() {
		assertThatIllegalArgumentException().isThrownBy(() -> new SystemInitializationProperties(true, " "));
	}

	/** 禁用时不要求配置引导用户名。 */
	@Test
	void permitsDisabledBootstrapWithoutUsername() {
		assertThat(new SystemInitializationProperties(false, null).enabled()).isFalse();
	}

	/** 不能以 login-local 的无数据库上下文执行首次授权。 */
	@Test
	void rejectsEnabledBootstrapWithoutDatabase() {
		new ApplicationContextRunner()
			.withUserConfiguration(AccessConfiguration.class, SystemInitializationConfiguration.class)
			.withBean(ClientRegistrationRepository.class, () -> mock(ClientRegistrationRepository.class))
			.withPropertyValues("ontoaxis.system.initialization.enabled=true",
					"ontoaxis.system.initialization.admin-username=ontoaxis")
			.run(context -> assertThat(context.getStartupFailure())
				.hasRootCauseMessage("首次初始化必须启用 PostgreSQL，请取消 login-local 并配置业务数据源"));
	}

}
