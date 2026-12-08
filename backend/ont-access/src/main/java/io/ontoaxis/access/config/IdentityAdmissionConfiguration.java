package io.ontoaxis.access.config;

import io.ontoaxis.access.IdentityAdmissionProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 独立注册认证准入属性，不依赖系统业务数据或授权提供端。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityAdmissionProperties.class)
public class IdentityAdmissionConfiguration {

}
