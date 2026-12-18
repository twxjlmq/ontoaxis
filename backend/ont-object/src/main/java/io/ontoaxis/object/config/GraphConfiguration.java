package io.ontoaxis.object.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 独立注册图库连接配置。由 Spring 在未启用定时任务时也完成绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GraphProperties.class)
public class GraphConfiguration {

}
