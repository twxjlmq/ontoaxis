package io.ontoaxis.app.config;

import java.util.Set;

import io.ontoaxis.core.util.SafeLogger;

import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * 在应用配置加载后、业务 Bean 初始化前安装进程级日志脱敏规则，覆盖启动期间的业务日志。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class LoggingInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

	@Override
	public void initialize(ConfigurableApplicationContext context) {
		Binder binder = Binder.get(context.getEnvironment());
		boolean enabled = binder.bind("ontoaxis.logging.masking-enabled", Boolean.class).orElse(true);
		Set<String> fields = binder.bind("ontoaxis.logging.sensitive-fields", Bindable.setOf(String.class))
			.orElse(Set.of());
		SafeLogger.configureMasking(enabled, fields);
	}

}
