package io.ontoaxis.basic.config;

import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.basic.repository.MenuRepository;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.core.repository.jpa.DefaultJpaRepository;
import io.ontoaxis.core.repository.jpa.EventPublishingJpaRepositoryFactoryBean;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * 在业务 JPA 实体工厂可用时装配基础模块的 Spring Data 仓储。业务事务由服务声明。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@AutoConfiguration(after = HibernateJpaAutoConfiguration.class,
		beforeName = "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration")
@ConditionalOnBean(EntityManagerFactory.class)
@EnableJpaRepositories(basePackageClasses = MenuRepository.class, repositoryBaseClass = DefaultJpaRepository.class,
		repositoryFactoryBeanClass = EventPublishingJpaRepositoryFactoryBean.class, enableDefaultTransactions = false)
class BasicJpaRepositoryConfiguration {

	/**
	 * 在应用启动时同步可信代码声明，不经用户管理入口执行。
	 * @param permissionCatalogService 代码声明目录及同步服务
	 * @return 启动同步任务
	 */
	@Bean
	ApplicationRunner permissionCatalogSynchronization(PermissionCatalogService permissionCatalogService) {
		return arguments -> permissionCatalogService.synchronizeCapabilities();
	}

}
