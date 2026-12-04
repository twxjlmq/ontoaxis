package io.ontoaxis.system.config;

import java.util.Optional;

import io.ontoaxis.access.service.AdministratorService;
import io.ontoaxis.platform.security.identity.IdentityInitializationService;
import io.ontoaxis.system.repository.JooqSystemInitializationRepository;
import io.ontoaxis.system.service.DefaultSystemInitializationService;
import org.jooq.DSLContext;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * 显式开启时装配有数据库事务保证的首次初始化扩展。
 *
 * <p>
 * 缺少 DSLContext 时启动失败，不以免数据库模式或内存状态代替持久化。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "ontoaxis.system.initialization", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(SystemInitializationProperties.class)
public class SystemInitializationConfiguration {

	/**
	 * 装配系统状态持久层和 access 的公开授权能力。
	 * @param properties 已验证的初始化配置
	 * @param dslContext 业务 PostgreSQL 上下文
	 * @param administratorService 本枢管理员授权能力
	 * @param clientRegistrationRepository 可信 OIDC 身份源配置
	 * @return 仅在认证后运行的一次性初始化扩展
	 */
	@Bean
	IdentityInitializationService identityInitializationService(SystemInitializationProperties properties,
			Optional<DSLContext> dslContext, AdministratorService administratorService,
			ClientRegistrationRepository clientRegistrationRepository) {
		return new DefaultSystemInitializationService(properties,
				new JooqSystemInitializationRepository(dslContext
					.orElseThrow(() -> new IllegalStateException("首次初始化必须启用 PostgreSQL，请取消 login-local 并配置业务数据源"))),
				administratorService, clientRegistrationRepository);
	}

}
