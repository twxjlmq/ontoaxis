package io.ontoaxis.access.config;

import java.util.Optional;

import io.ontoaxis.access.DefaultIdentityAdmissionService;
import io.ontoaxis.access.IdentityAdmissionProperties;
import io.ontoaxis.access.repository.JooqAdministratorRepository;
import io.ontoaxis.access.service.AdministratorService;
import io.ontoaxis.access.service.DefaultAdministratorService;
import org.jooq.DSLContext;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;

/**
 * 注册访问管理模块的配置属性，将装配职责与业务服务分离。
 *
 * <p>
 * {@link IdentityAdmissionProperties} 提供准入策略配置， {@link DefaultIdentityAdmissionService}
 * 通过构造器使用这些配置，不负责注册它们。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityAdmissionProperties.class)
public class AccessConfiguration {

	/**
	 * 装配本枢授权持久层，免数据库模式只能返回无管理员授权。
	 * @param dslContext 标准业务数据源提供的上下文，login-local 模式可缺省
	 * @return 本枢管理员授权服务
	 */
	@Bean
	AdministratorService administratorService(Optional<DSLContext> dslContext) {
		return new DefaultAdministratorService(new JooqAdministratorRepository(dslContext));
	}

}
