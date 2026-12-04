package io.ontoaxis.access.config;

import io.ontoaxis.access.DefaultIdentityAdmissionService;
import io.ontoaxis.access.IdentityAdmissionProperties;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 注册访问管理模块的配置属性，将装配职责与业务服务分离。
 *
 * <p>
 * {@link IdentityAdmissionProperties} 提供准入策略配置， {@link DefaultIdentityAdmissionService}
 * 通过构造器使用这些配置，不负责注册它们。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityAdmissionProperties.class)
public class AccessConfiguration {

}
