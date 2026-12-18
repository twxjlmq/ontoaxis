package io.ontoaxis.aip.config;

import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.aip.repository.LlmProviderRepository;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * 仅在配置业务数据库时装配模型注册仓储。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@AutoConfiguration(after = HibernateJpaAutoConfiguration.class,
		beforeName = "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration")
@ConditionalOnBean(EntityManagerFactory.class)
@EnableJpaRepositories(basePackageClasses = LlmProviderRepository.class, enableDefaultTransactions = false)
class ModelJpaConfiguration {

}
