package io.ontoaxis.logic.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 将确定性函数的资源限制绑定到服务端配置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LogicProperties.class)
public class LogicConfiguration {

}
