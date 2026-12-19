package io.ontoaxis.automation.config;

import io.ontoaxis.automation.service.AutomationService;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 单独调度已启用订阅和在途运行，固定延迟避免本节点积压。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "ontoaxis.tasks.enabled", havingValue = "true")
public class AutomationScheduler {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationScheduler.class);

	private final AutomationService automationService;

	/**
	 * @param automationService 自动化调度入口
	 */
	public AutomationScheduler(AutomationService automationService) {
		this.automationService = automationService;
	}

	/**
	 * @return 独立的串行后台线程
	 */
	@Bean(defaultCandidate = false)
	ThreadPoolTaskScheduler automationTimer() {
		ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
		scheduler.setThreadNamePrefix("automation-");
		return scheduler;
	}

	/** 由数据库租约协调多实例，存储不可用时等待下一轮。 */
	@Scheduled(fixedDelayString = "${ontoaxis.automation.poll-ms:2000}", scheduler = "automationTimer")
	public void dispatchAutomations() {
		try {
			this.automationService.dispatch();
		}
		catch (RuntimeException failure) {
			LOG.error("自动化调度中断，未完成运行将按租约恢复", failure);
		}
	}

}
