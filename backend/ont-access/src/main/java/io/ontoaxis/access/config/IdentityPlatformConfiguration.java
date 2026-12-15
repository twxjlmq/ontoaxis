package io.ontoaxis.access.config;

import java.util.Optional;

import io.ontoaxis.access.IdentityAdmissionProperties;
import io.ontoaxis.access.entity.OntAccessCredential;
import io.ontoaxis.access.integration.keycloak.KeycloakIdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;

import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * 注册身份准入、目录配置和默认目录适配器，允许应用替换目录实现。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityAdmissionProperties.class)
@EntityScan(basePackageClasses = OntAccessCredential.class)
@ImportAutoConfiguration(AccessJpaConfiguration.class)
public class IdentityPlatformConfiguration {

	/**
	 * 装配可替换的目录能力。
	 * @param registrations 可缺省OAuth2注册
	 * @return 无本地兜底的真实目录
	 */
	@Bean
	@ConditionalOnMissingBean(IdentityPlatformDirectory.class)
	IdentityPlatformDirectory identityPlatformDirectory(Optional<ClientRegistrationRepository> registrations) {
		return new KeycloakIdentityPlatformDirectory(registrations);
	}

}
