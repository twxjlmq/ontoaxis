package io.ontoaxis.basic.config;

import java.util.Optional;

import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.core.security.identity.IdentityInitializationService;
import io.ontoaxis.basic.repository.SystemInitializationRepository;
import io.ontoaxis.basic.service.AdministratorService;
import io.ontoaxis.basic.service.impl.DefaultSystemInitializationService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * 显式开启时装配有数据库事务保证的首次初始化扩展。
 *
 * <p>
 * 缺少 EntityManagerFactory 时启动失败，不以缺失数据源或内存状态代替持久化。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@Import(SystemPersistenceConfiguration.class)
@ConditionalOnProperty(prefix = "ontoaxis.system.initialization", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(SystemInitializationProperties.class)
public class SystemInitializationConfiguration {

	/**
	 * 装配系统状态持久层和 access 的公开授权能力。
	 * @param properties 已验证的初始化配置
	 * @param entityManagerFactory 业务 PostgreSQL 上下文
	 * @param systemInitializationRepository 状态行持久化
	 * @param administratorService 本枢管理员授权能力
	 * @param clientRegistrationRepository 可信 OIDC 身份源配置
	 * @return 仅在认证后运行的一次性初始化扩展
	 */
	@Bean
	IdentityInitializationService identityInitializationService(SystemInitializationProperties properties,
			Optional<EntityManagerFactory> entityManagerFactory,
			SystemInitializationRepository systemInitializationRepository, AdministratorService administratorService,
			ClientRegistrationRepository clientRegistrationRepository) {
		entityManagerFactory.orElseThrow(() -> new IllegalStateException("首次初始化必须启用 PostgreSQL，请配置业务数据源"));
		return new DefaultSystemInitializationService(properties, systemInitializationRepository, administratorService,
				clientRegistrationRepository);
	}

}
