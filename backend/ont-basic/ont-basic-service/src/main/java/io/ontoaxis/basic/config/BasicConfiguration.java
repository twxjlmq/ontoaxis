package io.ontoaxis.basic.config;

import java.util.Optional;

import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.repository.SystemInitializationRepository;
import io.ontoaxis.basic.service.AdministratorService;
import io.ontoaxis.basic.service.impl.DefaultSystemInitializationService;
import io.ontoaxis.core.security.identity.IdentityInitializationService;

import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * 定义基础模块的扫描与持久化边界，普通组件由 Spring 自动注入。
 * <p>
 * 首次初始化仅在显式开启并配置数据库时注册，不影响普通服务与权限目录同步。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackages = { "io.ontoaxis.basic.repository.impl", "io.ontoaxis.basic.service.impl",
		"io.ontoaxis.basic.integration.authorization" })
@EnableConfigurationProperties(SystemInitializationProperties.class)
@EntityScan(basePackageClasses = SysRole.class)
@ImportAutoConfiguration(BasicJpaRepositoryConfiguration.class)
public class BasicConfiguration {

	/**
	 * @return 由 Flyway 管理 DDL，Hibernate 仅校验映射。
	 */
	@Bean
	HibernatePropertiesCustomizer validateBasicSchema() {
		return properties -> properties.putIfAbsent("hibernate.hbm2ddl.auto", "validate");
	}

	/**
	 * 仅为开启首次初始化的应用装配管理员引导服务。
	 * @param properties 已验证的初始化配置
	 * @param entityManagerFactory 业务 PostgreSQL 上下文
	 * @param systemInitializationRepository 状态行持久化
	 * @param administratorService 本枢管理员授权能力
	 * @param clientRegistrationRepository 可信 OIDC 身份源配置
	 * @return 仅在认证后运行的一次性初始化扩展
	 */
	@Bean
	@ConditionalOnProperty(prefix = "ontoaxis.system.initialization", name = "enabled", havingValue = "true")
	IdentityInitializationService identityInitializationService(SystemInitializationProperties properties,
			Optional<EntityManagerFactory> entityManagerFactory,
			SystemInitializationRepository systemInitializationRepository, AdministratorService administratorService,
			ClientRegistrationRepository clientRegistrationRepository) {
		entityManagerFactory.orElseThrow(() -> new IllegalStateException("首次初始化必须启用 PostgreSQL，请配置业务数据源"));
		return new DefaultSystemInitializationService(properties, systemInitializationRepository, administratorService,
				clientRegistrationRepository);
	}

}
