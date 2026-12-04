package io.ontoaxis.platform.config;

import java.util.List;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.ModuleCapabilityProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 注册模块能力汇总设施，不依赖具体业务模块。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
public class CapabilityConfiguration {

	/**
	 * 建立唯一能力目录。
	 * @param moduleCapabilityProviders 所有模块公开的能力声明
	 * @return 经过一致性验证的目录
	 */
	@Bean
	CapabilityRegistry capabilityRegistry(List<ModuleCapabilityProvider> moduleCapabilityProviders) {
		return new CapabilityRegistry(moduleCapabilityProviders);
	}

}
