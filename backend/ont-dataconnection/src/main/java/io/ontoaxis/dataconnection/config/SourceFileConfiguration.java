package io.ontoaxis.dataconnection.config;

import io.ontoaxis.dataconnection.entity.OntSourceFile;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;

/** 在同一业务数据源装配接入文件持久层。 */
@Configuration(proxyBeanMethods = false)
@EntityScan(basePackageClasses = OntSourceFile.class)
@ImportAutoConfiguration(SourceFileJpaConfiguration.class)
public class SourceFileConfiguration {

}
