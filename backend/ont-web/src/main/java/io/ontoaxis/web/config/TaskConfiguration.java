package io.ontoaxis.web.config;

import io.ontoaxis.web.entity.OntTask;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;

/** 在同一业务数据源装配任务持久层。 */
@Configuration(proxyBeanMethods = false)
@EntityScan(basePackageClasses = OntTask.class)
@ImportAutoConfiguration(TaskJpaConfiguration.class)
public class TaskConfiguration {

}
