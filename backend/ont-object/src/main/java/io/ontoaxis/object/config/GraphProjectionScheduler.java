package io.ontoaxis.object.config;

import io.ontoaxis.object.service.impl.GraphProjectionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 投影任务使用独立单线程，故障隔离在负责人范围内。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = { "ontoaxis.tasks.enabled", "ontoaxis.graph.enabled" }, havingValue = "true")
public class GraphProjectionScheduler {

	private final GraphProjectionService graphProjectionService;

	/**
	 * @param graphProjectionService 事件投影服务
	 */
	public GraphProjectionScheduler(GraphProjectionService graphProjectionService) {
		this.graphProjectionService = graphProjectionService;
	}

	/**
	 * @return 受 Spring 生命周期管理的专用调度线程
	 */
	@Bean(defaultCandidate = false)
	static ThreadPoolTaskScheduler graphProjectionTimer() {
		var timer = new ThreadPoolTaskScheduler();
		timer.setThreadNamePrefix("graph-projector-");
		return timer;
	}

	/**
	 * 每次仅领取一个有界批次，重试时间由数据库记录。
	 */
	@Scheduled(fixedDelayString = "${ontoaxis.graph.poll-ms:1000}", scheduler = "graphProjectionTimer")
	public void project() {
		graphProjectionService.projectNextBatch();
	}

}
