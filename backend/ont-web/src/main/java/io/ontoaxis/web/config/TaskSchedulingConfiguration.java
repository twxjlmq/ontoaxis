package io.ontoaxis.web.config;

import io.ontoaxis.web.task.TaskWorker;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 显式启用单线程轮询，无内存待执行队列。 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "ontoaxis.tasks.enabled", havingValue = "true")
public class TaskSchedulingConfiguration {

	private final TaskWorker worker;

	public TaskSchedulingConfiguration(TaskWorker worker) {
		this.worker = worker;
	}

	/** 同步完成后再等待下一次调度，避免执行积压。 */
	@Scheduled(fixedDelay = 2000)
	public void runNextTask() {
		this.worker.runNext();
	}

}
