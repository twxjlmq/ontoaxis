package io.ontoaxis.access.config;

import java.util.Optional;

import io.ontoaxis.access.integration.keycloak.KeycloakIdentityPlatformDirectory;
import io.ontoaxis.platform.security.identity.IdentityPlatformDirectory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * 独立装配身份平台只读目录，缺少注册时保持应用可启动。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityPlatformProperties.class)
public class IdentityPlatformConfiguration {

	/**
	 * 装配可替换的目录能力。
	 * @param properties 部门根配置
	 * @param registrations 可缺省OAuth2注册
	 * @return 无本地兜底的真实目录
	 */
	@Bean
	@ConditionalOnMissingBean(IdentityPlatformDirectory.class)
	IdentityPlatformDirectory identityPlatformDirectory(IdentityPlatformProperties properties,
			Optional<ClientRegistrationRepository> registrations) {
		return new KeycloakIdentityPlatformDirectory(properties, registrations);
	}

}
