package io.ontoaxis.llm.config;

import io.ontoaxis.llm.entity.OntLlmProvider;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 装配模型提供商存储、凭据加密和服务商模板。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@Import(ModelCredentialConfiguration.class)
@EntityScan(basePackageClasses = OntLlmProvider.class)
@ImportAutoConfiguration(ModelJpaConfiguration.class)
@EnableConfigurationProperties(ModelPresetProperties.class)
public class ModelConfiguration {

}
