package io.ontoaxis.wiki.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 绑定知识检索参数，不依赖嵌入模型在线。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(WikiRetrievalProperties.class)
public class WikiRetrievalConfiguration {

}
