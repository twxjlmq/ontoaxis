package io.ontoaxis.core.config;

import io.ontoaxis.core.event.LoggingDataChangeListener;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 启用 Spring 事务事件监听并装配独立日志监听器，不注册自定义发布或分发设施。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement(order = 0)
public class DataChangeConfiguration {

	/**
	 * @return 不受审计标识影响的运行日志监听器
	 */
	@Bean
	LoggingDataChangeListener loggingDataChangeListener() {
		return new LoggingDataChangeListener();
	}

}
