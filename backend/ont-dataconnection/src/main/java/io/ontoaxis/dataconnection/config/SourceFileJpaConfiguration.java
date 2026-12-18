package io.ontoaxis.dataconnection.config;

import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.dataconnection.repository.SourceFileRepository;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * 有业务数据库时仅为接入文件仓储创建 Spring Data 代理，事务归公开服务方法。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@AutoConfiguration(after = HibernateJpaAutoConfiguration.class,
		beforeName = "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration")
@ConditionalOnBean(EntityManagerFactory.class)
@EnableJpaRepositories(basePackageClasses = SourceFileRepository.class, enableDefaultTransactions = false)
class SourceFileJpaConfiguration {

}
