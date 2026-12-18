package io.ontoaxis.dataconnection.config;

import io.ontoaxis.core.config.DataReadProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** 装配 Trino 协调器和数据库访问范围。 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({ TrinoProperties.class, DataReadProperties.class })
public class TrinoConfiguration {

}
