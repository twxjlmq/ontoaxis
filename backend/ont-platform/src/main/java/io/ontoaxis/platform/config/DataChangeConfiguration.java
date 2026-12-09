package io.ontoaxis.platform.config;

import io.ontoaxis.platform.event.DataChangeConsumer;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.platform.event.DefaultDataChangePublisher;
import io.ontoaxis.platform.event.LoggingDataChangeConsumer;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 装配通用变更通知与独立日志消费者，不依赖具体业务和数据库审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
public class DataChangeConfiguration {

	/**
	 * @param consumers 各模块装配的独立消费者
	 * @return 延迟查找消费者的提交后通知能力
	 */
	@Bean
	DataChangePublisher dataChangePublisher(ObjectProvider<DataChangeConsumer> consumers) {
		return new DefaultDataChangePublisher(() -> consumers.orderedStream().toList());
	}

	/**
	 * @return 不受审计标识影响的运行日志消费者
	 */
	@Bean
	DataChangeConsumer loggingDataChangeConsumer() {
		return new LoggingDataChangeConsumer();
	}

}
