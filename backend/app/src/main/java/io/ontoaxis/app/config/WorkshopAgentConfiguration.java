package io.ontoaxis.app.config;

import io.ontoaxis.aip.service.AgentReferences;
import io.ontoaxis.aip.service.PublishedAgentReader;
import io.ontoaxis.workshop.service.AgentReader;
import io.ontoaxis.workshop.service.WorkshopAgentReferences;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 应用发布时读取助手签名，助手删除时检查应用引用。两侧只消费各自声明的契约。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
public class WorkshopAgentConfiguration {

	/**
	 * @param publishedAgentReader 助手版本校验
	 * @return 供应用发布使用的签名入口
	 */
	@Bean
	AgentReader workshopAgentReader(PublishedAgentReader publishedAgentReader) {
		return publishedAgentReader::inputs;
	}

	/**
	 * @param workshopAgentReferences 生效的应用引用
	 * @return 助手删除保护
	 */
	@Bean
	AgentReferences agentReferences(WorkshopAgentReferences workshopAgentReferences) {
		return workshopAgentReferences::usesAgent;
	}

}
