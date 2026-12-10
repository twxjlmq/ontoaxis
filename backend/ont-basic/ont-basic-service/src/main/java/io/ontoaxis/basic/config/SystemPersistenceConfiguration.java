package io.ontoaxis.basic.config;

import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.repository.impl.JpaRoleRepository;

import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ComponentScan;

/**
 * 装配系统基础数据的JPA映射；复用同一数据源的JpaTransactionManager，不额外创建连接池。
 * <p>
 * Flyway独占DDL，Hibernate仅校验；实体扫描范围只覆盖本模块，不自动扫描其他业务模块。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = JpaRoleRepository.class)
@EntityScan(basePackageClasses = SysRole.class)
public class SystemPersistenceConfiguration {

	/**
	 * @return 禁止JPA隐式建表的缺省校验配置。
	 */
	@Bean
	HibernatePropertiesCustomizer validateSystemSchema() {
		return properties -> properties.putIfAbsent("hibernate.hbm2ddl.auto", "validate");
	}

}
